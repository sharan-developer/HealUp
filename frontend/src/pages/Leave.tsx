import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { get } from "../services/api";
import { usePortal } from "../context/Portal";
import { Field, Select, Panel, Stats, Tag, Empty } from "../components/Common";
import { date, hour, day, match } from "../utils/date";
import type { Row } from "../types";
export function balance(d, id, year = d.me.today.slice(0, 4)) {
  return (
    d.policy.annual -
    d.leaves
      .filter(
        (l) =>
          l.doctor === id &&
          l.status !== "REJECTED" &&
          l.starts.startsWith(year),
      )
      .reduce(
        (s, l) =>
          s + 1 + (Date.parse(l.ends) - Date.parse(l.starts)) / 86400000,
        0,
      )
  );
}
export function Leave({ centre = false }) {
  const { d, q, save, go } = usePortal(),
    [starts, start] = useState(d.me.today),
    [ends, end] = useState(starts),
    [reason, why] = useState(""),
    [selected, pick] = useState(0),
    [id, select] = useState(0),
    [remarks, write] = useState(""),
    [doctor, filter] = useState(""),
    [limit, more] = useState(6);
  const admin = d.me.role === "SUPER_ADMIN",
    doc = (id) => d.doctors.find((a) => a.user_id === id);
  const list = d.leaves.filter((l) =>
      match(q, doc(l.doctor)?.name, l.status, l.reason),
    ),
    l = list.find((l) => l.id === selected) || list[0];
  const current = admin
    ? l
    : { doctor: d.me.id, starts, ends, status: "PENDING" };
  const affected = d.appointments.filter((a) =>
    centre
      ? a.status === "RESCHEDULE_REQUIRED" &&
        match(q, a.patient_name, a.ref, a.clinician)
      : current &&
        a.doctor === current.doctor &&
        day(a.starts) >= current.starts &&
        day(a.starts) <= current.ends &&
        [
          "BOOKED",
          "RESCHEDULE_REQUIRED",
          "CHECKED_IN",
          "IN_CONSULTATION",
        ].includes(a.status),
  );
  const a = affected.find((a) => a.id === id) || affected[0];
  const slots = useQuery<Row[]>({
    queryKey: ["options", a?.id, l?.status],
    enabled: admin && !!a,
    queryFn: () => get("/rescheduling/" + a.id),
    refetchInterval: 20000,
  });
  const alternatives = slots.data || [],
    ids = [...new Set(alternatives.map((x) => x.doctor))],
    shown = alternatives.filter((x) => !doctor || x.doctor == doctor);
  const summary = (
    <Stats
      items={{
        "Visits affected": affected.length,
        Patients: new Set(affected.map((a) => a.patient)).size,
        "Days left": balance(d, current?.doctor, current?.starts?.slice(0, 4)),
      }}
    />
  );
  if (!admin)
    return (
      <div className="split">
        <Panel title="Request leave">
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              if (await save("/leaves", { starts, ends, reason })) why("");
            }}
          >
            <div className="grid2">
              <Field
                label="First day"
                type="date"
                min={d.me.today}
                value={starts}
                onChange={(e) => {
                  start(e.target.value);
                  end(e.target.value);
                }}
              />
              <Field
                label="Last day"
                type="date"
                min={starts}
                value={ends}
                onChange={(e) => end(e.target.value)}
              />
            </div>
            <label>
              Reason
              <textarea
                required
                value={reason}
                onChange={(e) => why(e.target.value)}
              />
            </label>
            {summary}
            <p>
              Up to {d.policy.consecutive} consecutive days. Affected patients
              will need a new time if approved.
            </p>
            <button>Submit request</button>
          </form>
        </Panel>
        <Panel title="Requests">
          {!list.length && <Empty />}
          {list.map((l) => (
            <div key={l.id} className="record">
              <Tag>{l.status}</Tag>
              <h4>
                {date(l.starts)} – {date(l.ends)}
              </h4>
              <p>
                {l.reason} · {l.remarks}
              </p>
            </div>
          ))}
        </Panel>
      </div>
    );
  async function decide(approve) {
    if (await save("/admin/leaves/" + l.id, { approve, remarks })) {
      write("");
      if (approve && affected.length) go("rescheduling");
    }
  }
  return (
    <>
      {!centre && (
        <Panel title="Leave requests">
          <Select
            label="Request"
            empty=""
            items={list.map((l) => ({
              id: l.id,
              name:
                doc(l.doctor)?.name + " · " + date(l.starts) + " · " + l.status,
            }))}
            value={l?.id}
            onChange={(e) => {
              pick(+e.target.value);
              filter("");
              write("");
              select(0);
            }}
          />
          {l && (
            <>
              <h3>
                {doc(l.doctor)?.department_name} · {date(l.starts)} –{" "}
                {date(l.ends)}
              </h3>
              <p>
                {l.reason} {l.remarks}
              </p>
              {summary}
              {l.status === "PENDING" && (
                <>
                  <Field
                    label="Administrator remarks"
                    value={remarks}
                    onChange={(e) => write(e.target.value)}
                  />
                  <div className="row">
                    <button
                      disabled={!remarks.trim()}
                      onClick={() => decide(true)}
                    >
                      Approve leave
                    </button>
                    <button
                      className="outline"
                      disabled={!remarks.trim()}
                      onClick={() => decide(false)}
                    >
                      Reject
                    </button>
                  </div>
                </>
              )}
            </>
          )}
        </Panel>
      )}
      {a ? (
        <div className="impact">
          <Panel title={"Affected visits · " + affected.length}>
            {affected.map((x) => (
              <button
                key={x.id}
                className={"impactrow " + (a.id === x.id ? "chosen" : "")}
                onClick={() => {
                  select(x.id);
                  filter("");
                  more(6);
                }}
              >
                <span>
                  {x.patient_name}
                  <p>
                    {x.ref} · {date(x.starts)} {hour(x.starts)}
                  </p>
                </span>
                {x.proposed_time && <Tag>Proposed</Tag>}
              </button>
            ))}
          </Panel>
          <Panel title="Replacement options">
            <small>
              {a.clinician} · {a.treatment_name}
            </small>
            <Stats
              items={{
                "Other doctors": ids.filter((i) => i !== a.doctor).length,
                "Open slots": alternatives.length,
              }}
            />
            <p>
              For the selected visit, ranked by distance from the original time
              across seven days.{" "}
              {centre
                ? "Leave unresolved by skipping a visit."
                : "Approve leave before proposing a change."}
            </p>
            <Select
              label="Clinician"
              items={ids.map((id) => ({
                id,
                name: doc(id)?.name + (id === a.doctor ? " · Original" : ""),
              }))}
              value={doctor}
              onChange={(e) => filter(e.target.value)}
            />
            {slots.isPending ? (
              <div className="skeleton" />
            ) : !shown.length ? (
              <Empty>No suitable openings</Empty>
            ) : (
              shown.slice(0, limit).map((x) => (
                <div className="line spread" key={x.doctor + x.starts}>
                  <div>
                    <b>{doc(x.doctor)?.name}</b>
                    <p>
                      {date(x.starts)} · {hour(x.starts)}
                    </p>
                  </div>
                  {a.status === "RESCHEDULE_REQUIRED" && (
                    <button
                      className="outline"
                      onClick={() =>
                        save(
                          "/rescheduling/" + a.id + "/propose",
                          { doctor: x.doctor, starts: x.starts },
                          "post",
                          "Sent for patient review",
                        )
                      }
                    >
                      Propose
                    </button>
                  )}
                </div>
              ))
            )}
            {shown.length > limit && (
              <button className="link" onClick={() => more(limit + 12)}>
                More options
              </button>
            )}
          </Panel>
        </div>
      ) : (
        <Empty>No affected visits</Empty>
      )}
    </>
  );
}
