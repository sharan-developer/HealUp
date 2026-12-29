import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { get } from "../../services/api";
import { usePortal } from "../../context/Portal";
import {
  Field,
  Select,
  Modal,
  Panel,
  Tag,
  values,
  Photo,
  Empty,
} from "../../components/Common";
import { Schedule } from "../doctor/Schedule";
import { match, money, date } from "../../utils/date";
import type { Row } from "../../types";
export function Manage({ kind }) {
  const { d, q, save } = usePortal(),
    [edit, set] = useState<Row>(),
    [schedule, show] = useState(0),
    [remove, ask] = useState<Row>();
  const doctors = kind === "doctors",
    treat = kind === "treatments",
    rows = (d[kind] as Row[]).filter((a) =>
      match(q, a.name, a.specialty, a.description, a.email),
    );
  const close = () => {
    set(undefined);
    ask(undefined);
    show(0);
  };
  return (
    <Panel
      title={rows.length + " " + kind}
      action={
        <button onClick={() => set({})}>+ Add {kind.slice(0, -1)}</button>
      }
    >
      {rows.map((a) => (
        <div className="line spread" key={a.id}>
          <div className="row">
            {doctors && <Photo doc={a} />}
            <div>
              <h4>{a.name}</h4>
              {doctors ? (
                <p>
                  {a.specialty} · {money(a.fee)} ·{" "}
                  {d.appointments.filter((x) => x.doctor === a.user_id).length}{" "}
                  visits · {a.active ? "Active" : "Inactive"}
                </p>
              ) : (
                <p>{a.description}</p>
              )}
            </div>
          </div>
          <div className="row">
            <button className="outline" onClick={() => set(a)}>
              Edit
            </button>
            {doctors ? (
              <button className="link" onClick={() => show(a.user_id)}>
                Schedule
              </button>
            ) : (
              <button className="link danger" onClick={() => ask(a)}>
                Delete
              </button>
            )}
          </div>
        </div>
      ))}
      {schedule > 0 && (
        <Modal title="Doctor schedule" close={close}>
          <Schedule key={schedule} doctor={schedule} readonly />
        </Modal>
      )}
      {remove && (
        <Modal title={"Delete " + remove.name + "?"} close={close}>
          <button
            onClick={async () => {
              if (await save("/admin/" + kind + "/" + remove.id, {}, "delete"))
                close();
            }}
          >
            Confirm deletion
          </button>
        </Modal>
      )}
      {edit && (
        <Modal
          title={(edit.id ? "Edit " : "Add ") + kind.slice(0, -1)}
          close={close}
        >
          <form
            onSubmit={async (e) => {
              const f = values(e);
              if (
                await save("/admin/" + kind, {
                  ...f,
                  id: doctors ? edit.user_id : edit.id,
                  active: f.active === "on",
                })
              )
                close();
            }}
          >
            <Field label="Name" name="name" defaultValue={edit.name} />
            {(doctors || treat) && (
              <Select
                label="Department"
                required
                items={d.departments}
                name="department"
                empty="Select"
                defaultValue={edit.department}
              />
            )}
            {doctors && (
              <>
                <Field
                  label="Email"
                  name="email"
                  type="email"
                  defaultValue={edit.email}
                />
                {!edit.id && (
                  <Field
                    label="Initial password"
                    name="password"
                    type="password"
                    minLength={8}
                  />
                )}
                <div className="grid2">
                  {["specialty", "qualification", "experience", "fee"].map(
                    (k, i) => (
                      <Field
                        label={k}
                        name={k}
                        key={k}
                        defaultValue={edit[k]}
                        type={i < 2 ? "text" : "number"}
                        min={i === 3 ? 1 : 0}
                      />
                    ),
                  )}
                </div>
                <label className="row">
                  <input
                    type="checkbox"
                    name="active"
                    defaultChecked={edit.active ?? true}
                  />
                  Active
                </label>
              </>
            )}
            {treat && (
              <Field
                label="Description"
                name="description"
                defaultValue={edit.description}
              />
            )}
            <button>Save</button>
          </form>
        </Modal>
      )}
    </Panel>
  );
}
export function Settings() {
  const { d, save } = usePortal();
  return (
    <Panel title="Leave policy">
      <form onSubmit={(e) => save("/admin/policy", values(e), "put")}>
        <Field
          label="Days per year"
          type="number"
          min="1"
          defaultValue={d.policy.annual}
          name="annual"
        />
        <Field
          label="Consecutive days"
          type="number"
          min="1"
          defaultValue={d.policy.consecutive}
          name="consecutive"
        />
        <button>Update policy</button>
      </form>
    </Panel>
  );
}
export function Audit() {
  const [application, setApplication] = useState(false);
  return (
    <>
      <div className="row" role="group" aria-label="Log view">
        {["Account activity", "Application logs"].map((label, i) => (
          <button key={label} aria-pressed={application === Boolean(i)}
            className={application === Boolean(i) ? "primary" : "outline"}
            onClick={() => setApplication(Boolean(i))}>{label}</button>
        ))}
      </div>
      {application ? <ApplicationLogs /> : <AccountActivity />}
    </>
  );
}

const logTime = new Intl.DateTimeFormat("en-IN", {
  dateStyle: "medium", timeStyle: "medium", timeZone: "Asia/Kolkata",
});

function ApplicationLogs() {
  const { q } = usePortal();
  const [level, setLevel] = useState("");
  const logs = useQuery<Row[]>({
    queryKey: ["admin", "application-logs"],
    queryFn: () => get("/admin/application-logs"),
    refetchInterval: 15000,
    gcTime: 0,
    retry: false,
  });
  const rows = (logs.data ?? []).filter(r =>
    (!level || r.level === level) && match(q, r.message, r.logger, r.level));
  return (
    <Panel>
      <div className="row spread">
        <small>Latest 200 events · Refreshes every 15 seconds</small>
        <div className="row">
          <select aria-label="Log level" value={level} onChange={e => setLevel(e.target.value)}>
            <option value="">All levels</option>
            {["ERROR", "WARN", "INFO", "DEBUG", "TRACE"].map(l => <option key={l}>{l}</option>)}
          </select>
          <button className="outline" disabled={logs.isFetching}
            onClick={() => logs.refetch()}>Refresh</button>
        </div>
      </div>
      {logs.isPending ? <p>Loading application logs…</p> :
        logs.isError ? <p role="alert">Unable to load logs. Try refreshing.</p> :
        !rows.length ? <Empty>{logs.data.length ? "No matching logs" : "No application logs yet"}</Empty> :
        <section className="scroll">
          <table aria-label="Application logs">
            <thead><tr><th>Time (IST)</th><th>Level</th><th>Class</th><th>Message</th></tr></thead>
            <tbody>{rows.map(r => (
              <tr key={r.id}>
                <td>{logTime.format(Number(r.recorded))}</td>
                <td><Tag>{r.level}</Tag></td>
                <td>{r.logger}</td><td>{r.message}</td>
              </tr>
            ))}</tbody>
          </table>
        </section>}
    </Panel>
  );
}

function AccountActivity() {
  const { d, q } = usePortal();
  return (
    <section className="scroll">
      <table>
        <thead>
          <tr>
            <th>Activity</th>
            <th>Account</th>
            <th>Recorded</th>
          </tr>
        </thead>
        <tbody>
          {d.audit
            .filter((a) => match(q, a.event, a.name))
            .map((a) => (
              <tr key={a.id}>
                <td>{a.event}</td>
                <td>{a.name}</td>
                <td>{a.created_at.replace("T", " ")}</td>
              </tr>
            ))}
        </tbody>
      </table>
    </section>
  );
}
