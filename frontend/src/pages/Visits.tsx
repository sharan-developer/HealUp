import { useState } from "react";
import { motion } from "framer-motion";
import { Download, Plus, Trash2 } from "lucide-react";
import { usePortal } from "../context/Portal";
import {
  Field,
  Modal,
  Panel,
  Empty,
  Tag,
  Select,
  values,
  Photo,
} from "../components/Common";
import { date, hour, day, match, money } from "../utils/date";
import { download } from "../utils/pdf";
import type { Row } from "../types";
export function Visit({ a, compact = false }) {
  const { d, save, go } = usePortal(),
    [details, show] = useState(false),
    [cancel, ask] = useState(false);
  const patient = d.me.role === "PATIENT",
    doctor = d.me.role === "DOCTOR",
    doc = d.doctors.find((x) => x.user_id === a.doctor),
    replacement = d.doctors.find((x) => x.user_id === a.proposed_doctor),
    queue = d.queue.find((x) => x.appointment === a.id);
  const update = (s) => save("/appointments/" + a.id + "/" + s);
  return (
    <motion.div layout="position" className="visit">
      <div className="row spread">
        <div className="row">
          {patient ? (
            <Photo doc={doc} />
          ) : (
            <b className="time">{hour(a.starts)}</b>
          )}
          <div>
            <h4>{patient ? a.clinician : a.patient_name}</h4>
            <p>
              {patient
                ? a.department_name
                : doctor
                  ? a.treatment_name
                  : a.clinician}{" "}
              · {date(a.starts)} {patient && hour(a.starts)}
            </p>
          </div>
        </div>
        <Tag>{a.status}</Tag>
      </div>
      {queue && (
        <div className="notice">
          Ticket #{queue.ticket} · Serving {queue.serving || "—"} ·{" "}
          {a.status === "IN_CONSULTATION" ? 0 : queue.ahead} ahead · Estimated
          wait{" "}
          {a.status === "IN_CONSULTATION" ? 0 : queue.ahead * queue.duration}{" "}
          min
        </div>
      )}
      {patient && a.proposed_time && (
        <div className="notice">
          <h4>Proposed change</h4>
          <p>
            {replacement?.name} · {date(a.proposed_time)} at{" "}
            {hour(a.proposed_time)}
          </p>
          <div className="row">
            {["Accept", "Reject"].map((s) => (
              <button
                key={s}
                onClick={() =>
                  save("/rescheduling/" + a.id + "/" + s.toLowerCase(), {
                    doctor: a.proposed_doctor,
                    starts: a.proposed_time,
                  })
                }
              >
                {s}
              </button>
            ))}
          </div>
        </div>
      )}
      <div className="row">
        <button className="link" onClick={() => show(true)}>
          View details
        </button>
        {patient &&
          (a.status === "RESCHEDULE_REQUIRED" ||
            (a.status === "BOOKED" &&
              a.starts > d.me.local_time.replace(" ", "T"))) && (
            <>
              <button
                className="outline"
                onClick={() => go("book?move=" + a.id)}
              >
                Reschedule
              </button>
              <button className="link danger" onClick={() => ask(true)}>
                Cancel
              </button>
            </>
          )}
        {doctor && (
          <>
            {a.status === "BOOKED" && day(a.starts) === d.me.today && (
              <button onClick={() => update("CHECKED_IN")}>Check in</button>
            )}
            {a.status === "BOOKED" &&
              a.starts < d.me.local_time.replace(" ", "T") && (
                <button className="outline" onClick={() => update("NO_SHOW")}>
                  No-show
                </button>
              )}
            {a.status === "CHECKED_IN" && (
              <button onClick={() => update("IN_CONSULTATION")}>
                Start consultation
              </button>
            )}
            {a.status === "IN_CONSULTATION" && (
              <button onClick={() => go("write")}>Write prescription</button>
            )}
          </>
        )}
      </div>
      {details && (
        <Modal close={() => show(false)} title={a.ref}>
          <p>
            {a.patient_name} · {a.dob} {a.phone}
          </p>
          <h3>{a.clinician}</h3>
          <p>
            {a.treatment_name} · {date(a.starts)} at {hour(a.starts)}
          </p>
          <p>{a.reason}</p>
          {d.history
            .filter((x) => x.appointment === a.id)
            .map((x, i) => (
              <p key={i}>
                {x.event} · {date(x.starts)} {hour(x.starts)}
              </p>
            ))}
          <button onClick={() => download(a)}>
            <Download /> Appointment PDF
          </button>
        </Modal>
      )}
      {cancel && (
        <Modal title="Cancel appointment?" close={() => ask(false)}>
          <p>
            {date(a.starts)} · {a.clinician}
          </p>
          <button
            onClick={async () => {
              if (await update("CANCELLED")) ask(false);
            }}
          >
            Confirm cancellation
          </button>
        </Modal>
      )}
    </motion.div>
  );
}
export function Visits({ page }) {
  const { d, q } = usePortal(),
    [filter, set] = useState("All"),
    [limit, more] = useState(15);
  const rows = d.appointments.filter(
    (a) =>
      match(
        q,
        a.patient_name,
        a.clinician,
        a.ref,
        a.status,
        a.treatment_name,
      ) &&
      (page !== "today" || day(a.starts) === d.me.today) &&
      (filter === "All" ||
        (filter === "Upcoming"
          ? a.starts >= d.me.local_time.replace(" ", "T")
          : filter === "Previous"
            ? a.starts < d.me.local_time.replace(" ", "T")
            : a.status === filter)),
  );
  return (
    <Panel
      title={rows.length + " visits"}
      action={
        <Select
          label="Show"
          items={[
            "All",
            "Upcoming",
            "Previous",
            ...new Set(d.appointments.map((a) => a.status)),
          ]}
          empty=""
          onChange={(e) => set(e.target.value)}
        />
      }
    >
      {!rows.length && <Empty />}
      {rows.slice(0, limit).map((a) => (
        <Visit key={a.id} a={a} />
      ))}
      {rows.length > limit && (
        <button onClick={() => more(limit + 15)}>Load more</button>
      )}
    </Panel>
  );
}
export function Write() {
  const { d, save, go } = usePortal(),
    [rows, set] = useState<number[]>([0]);
  const a = d.appointments.find((a) => a.status === "IN_CONSULTATION");
  if (!a)
    return <Empty>Start a consultation from today’s appointments first.</Empty>;
  const fields = ["name", "dosage", "frequency", "duration", "instructions"];
  return (
    <Panel title={a.patient_name + " · " + a.ref}>
      <p>
        {a.dob} · {a.phone} · {a.reason}
      </p>
      <p>
        {a.clinician} · {a.treatment_name}
      </p>
      <form
        onSubmit={async (e) => {
          const f = values(e);
          if (
            await save(
              "/consultations/" + a.id,
              {
                symptoms: f.symptoms,
                diagnosis: f.diagnosis,
                notes: f.notes,
                followUp: f.followUp || null,
                advice: f.advice,
                medicines: rows.map((i) =>
                  Object.fromEntries(fields.map((k) => [k, f[k + i]])),
                ),
              },
              "post",
              "Consultation completed",
            )
          )
            go("records");
        }}
      >
        <div className="grid2">
          <Field name="symptoms" label="Symptoms" />
          <Field name="diagnosis" label="Diagnosis" />
        </div>
        <label>
          Patient-visible notes
          <textarea required name="notes" />
        </label>
        {rows.map((i) => (
          <div key={i} className="filters">
            {fields.map((k) => (
              <Field
                key={k}
                label={k === "name" ? "Medicine" : k}
                name={k + i}
              />
            ))}
            <button
              type="button"
              className="ghost"
              aria-label="Remove medicine"
              onClick={() => set(rows.filter((x) => x !== i))}
            >
              <Trash2 />
            </button>
          </div>
        ))}
        <button
          className="outline"
          type="button"
          onClick={() => set([...rows, Date.now()])}
        >
          <Plus /> Add medicine
        </button>
        <Field
          label="Follow-up"
          name="followUp"
          type="date"
          min={d.me.today}
          required={false}
        />
        <Field label="Additional advice" name="advice" required={false} />
        <button>Complete consultation</button>
      </form>
    </Panel>
  );
}
export function Records({ rx = false, short = false }) {
  const { d, q } = usePortal(),
    [doctor, set] = useState(""),
    [on, filter] = useState("");
  const rows = d.appointments
    .slice()
    .reverse()
    .flatMap((a) => {
      const c = d.prescriptions.find((x) => x.appointment === a.id);
      if (!c) return [];
      const meds = d.medicines.filter((x) => x.consultation === c.id);
      if (
        (rx && !meds.length) ||
        (doctor && doctor != a.doctor) ||
        (on && on !== day(a.starts)) ||
        !match(
          q,
          a.patient_name,
          a.clinician,
          c.diagnosis,
          ...meds.map((m) => m.name),
        )
      )
        return [];
      return [
        <div key={a.id} className="record">
          <small>
            {date(a.starts)} · {a.department_name}
          </small>
          <h4>{d.me.role === "DOCTOR" ? a.patient_name : a.clinician}</h4>
          {!short && (
            <>
              <b>{c.diagnosis}</b>
              <p>{c.symptoms}</p>
              <p>{c.notes}</p>
              <p>{c.advice}</p>
            </>
          )}
          {meds.map((m) => (
            <p key={m.id}>
              {m.name} · {m.dosage} · {m.frequency} · {m.duration} ·{" "}
              {m.instructions}
            </p>
          ))}
          {!short && (
            <>
              {c.follow_up && <p>Follow-up · {date(c.follow_up)}</p>}
              <button
                className="link"
                onClick={() => download(a, c, meds as any)}
              >
                <Download /> PDF · RX-{c.id}
              </button>
            </>
          )}
        </div>,
      ];
    });
  return (
    <Panel
      title={rx ? "Prescriptions" : "Consultation timeline"}
      link={short && (rx ? "prescriptions" : "records")}
    >
      {!short && (
        <div className="filters">
          <Field
            label="Visit date"
            type="date"
            required={false}
            onChange={(e) => filter(e.target.value)}
          />
          <Select
            label="Doctor"
            items={d.doctors.map((a) => ({ id: a.user_id, name: a.name }))}
            onChange={(e) => set(e.target.value)}
          />
        </div>
      )}
      {rows.length ? rows.slice(0, short ? 2 : undefined) : <Empty />}
    </Panel>
  );
}
export function Payments({ short = false }) {
  const { d, q, save } = usePortal();
  return (
    <Panel title="Payments · simulation" link={short && "payments"}>
      <p>Demo only. No money changes hands.</p>
      {d.payments
        .filter((p) => {
          let a = d.appointments.find((a) => a.id === p.appointment);
          return match(q, a?.ref, a?.patient_name, p.method);
        })
        .slice(0, short ? 2 : undefined)
        .map((p) => {
          const a = d.appointments.find((a) => a.id === p.appointment)!;
          return (
            <div className="line spread" key={p.id}>
              <div>
                <h4>
                  {money(p.amount)} · {a.ref}
                </h4>
                <p>
                  {a.patient_name} · {p.method} ·{" "}
                  {p.paid_at ? "Paid " + date(p.paid_at) : a.status}
                </p>
              </div>
              {p.paid_at ? (
                <button
                  className="link"
                  onClick={() => download(a, undefined, [], p)}
                >
                  <Download /> Receipt
                </button>
              ) : (
                !["CANCELLED", "NO_SHOW"].includes(a.status) && (
                  <button onClick={() => save("/payments/" + a.id)}>
                    {d.me.role === "PATIENT"
                      ? "Simulate payment"
                      : "Confirm at desk"}
                  </button>
                )
              )}
            </div>
          );
        })}
      {!d.payments.length && <Empty />}
    </Panel>
  );
}
