import { useState } from "react";
import { useQuery, useQueries } from "@tanstack/react-query";
import { motion } from "framer-motion";
import { Check, CalendarDays, ArrowRight } from "lucide-react";
import { get } from "../../services/api";
import { usePortal } from "../../context/Portal";
import {
  Photo,
  Panel,
  Empty,
  Modal,
  Field,
  Button,
  Select,
  Tag,
} from "../../components/Common";
import { date, day, hour, shift, money, match } from "../../utils/date";
import type { Row } from "../../types";
import { useSearchParams } from "react-router-dom";
import { useOpenings } from "../../hooks/useOpenings";
export function Directory({ treatments = false }) {
  const { d, q, go } = usePortal(),
    [department, dep] = useState(""),
    [specialty, spec] = useState(""),
    [fee, max] = useState(""),
    [years, min] = useState(""),
    [available, when] = useState(""),
    [profile, view] = useState<Row>();
  const openings = useOpenings();
  const doctors = d.doctors.map(
    (a, i) =>
      ({ ...a, next: openings[i].data, loading: openings[i].isPending }) as Row,
  );
  const list = doctors.filter(
    (a) =>
      (!department || department == a.department) &&
      match(q, a.name, a.department_name, a.specialty) &&
      (!specialty || a.specialty === specialty) &&
      (!fee || a.fee <= +fee) &&
      a.experience >= +years &&
      (!available ||
        (available === "Today" ? day(a.next) === d.me.today : a.next)),
  );
  const book = (a) => go("book?doctor=" + a.user_id);
  return (
    <>
      <section className="filters">
        <Select
          label="Department"
          items={d.departments}
          onChange={(e) => dep(e.target.value)}
        />
        {!treatments && (
          <>
            <Select
              label="Specialty"
              items={[...new Set(doctors.map((a) => a.specialty))]}
              onChange={(e) => spec(e.target.value)}
            />
            <Select
              label="Availability"
              items={["Today", "Next 8 days"]}
              onChange={(e) => when(e.target.value)}
            />
            <Field
              label="Max fee ₹"
              type="number"
              min="0"
              placeholder="Any"
              onChange={(e) => max(e.target.value)}
            />
            <Field
              label="Min years"
              type="number"
              min="0"
              placeholder="Any"
              onChange={(e) => min(e.target.value)}
            />
          </>
        )}
      </section>
      <div className="cards">
        {treatments
          ? d.treatments
              .filter(
                (t) =>
                  (!department || department == t.department) &&
                  match(q, t.name, t.description),
              )
              .map((t) => (
                <Panel key={t.id} title={t.name}>
                  <small>{d.departments.find(dep => dep.id === t.department)?.name}</small>
                  <p>{t.description}</p>
                  {!doctors.some(a => a.department === t.department) && <Empty>No doctors available</Empty>}
                  {doctors
                    .filter((a) => a.department === t.department)
                    .map((a) => (
                      <button
                        className="line link"
                        key={a.id}
                        onClick={() =>
                          go("book?doctor=" + a.user_id + "&treatment=" + t.id)
                        }
                      >
                        {a.name} · {money(a.fee)} <ArrowRight />
                      </button>
                    ))}
                </Panel>
              ))
          : list.map((a) => (
              <motion.section whileHover={{ y: -3 }} key={a.id}>
                <div className="row">
                  <Photo doc={a} />
                  <div>
                    <h3>{a.name}</h3>
                    <p>
                      {a.specialty} · {a.qualification}
                    </p>
                  </div>
                </div>
                <p>
                  {a.department_name} · {a.experience} years · {money(a.fee)}
                </p>
                <strong>
                  {a.loading
                    ? "Checking schedule…"
                    : a.next
                      ? "Next · " + date(a.next) + " at " + hour(a.next)
                      : "No slots in 8 days"}
                </strong>
                <div className="row">
                  <button className="outline" onClick={() => view(a)}>
                    View profile
                  </button>
                  <Button onClick={() => book(a)}>Book visit</Button>
                </div>
              </motion.section>
            ))}
      </div>
      {!treatments && !list.length && <Empty />}
      {profile && (
        <Modal title={profile.name} close={() => view(undefined)}>
          <Photo doc={profile} />
          <p>
            {profile.qualification} · {profile.experience} years in{" "}
            {profile.specialty}
          </p>
          {d.treatments
            .filter((t) => t.department === profile.department)
            .map((t) => (
              <p key={t.id}>{t.name}</p>
            ))}
          <button onClick={() => book(profile)}>
            Book · {money(profile.fee)}
          </button>
        </Modal>
      )}
    </>
  );
}
export default function Booking() {
  const { d, save, go } = usePortal(),
    [params] = useSearchParams(),
    old = d.appointments.find((a) => a.id == params.get("move"));
  const [doctor, choose] = useState(
      old?.doctor || Number(params.get("doctor")),
    ),
    doc = d.doctors.find((a) => a.user_id === doctor);
  const [treatment, pick] = useState(
      old?.treatment || Number(params.get("treatment")),
    ),
    t = d.treatments.find((a) => a.id === treatment);
  const [step, set] = useState(old || (doctor && treatment) ? 2 : 0),
    [on, change] = useState(d.me.today),
    [starts, slot] = useState(""),
    [reason, why] = useState(old?.reason || ""),
    [method, pay] = useState("HOSPITAL"),
    [busy, wait] = useState(false);
  const slots = useQuery({
    queryKey: ["slots", doctor, on, old?.id],
    enabled: !!doctor && step === 3,
    queryFn: () => get("/schedules/slots", { doctor, date: on, skip: old?.id }),
    refetchInterval: 12000,
  });
  const titles = [
    "Select a treatment",
    "Choose a doctor",
    "Select a date",
    "Choose a time",
    "Reason for visit",
    "Review appointment",
    "Payment method",
  ];
  const next = () => set(step + 1);
  async function confirm() {
    wait(true);
    const ok = old
      ? await save("/rescheduling/" + old.id + "/move", { doctor, starts })
      : await save("/appointments", {
          doctor,
          treatment,
          starts,
          reason,
          method,
        });
    wait(false);
    if (ok) set(7);
    else {
      slot("");
      set(3);
      slots.refetch();
    }
  }
  if (step === 7)
    return (
      <motion.section
        initial={{ scale: 0.9 }}
        animate={{ scale: 1 }}
        className="success"
      >
        <Check />
        <h2>Appointment confirmed</h2>
        <p>
          {doc?.name} · {date(on)} · {hour(starts)}
        </p>
        <button onClick={() => go("appointments")}>My appointments</button>
      </motion.section>
    );
  return (
    <div className="split">
      <section>
        <small className="eyebrow">
          {old ? "Reschedule" : "Step " + (step + 1) + " of 7"}
        </small>
        <h2>{titles[step]}</h2>
        {((step === 0 && !d.treatments.length) ||
          (step === 1 &&
            !d.doctors.some((a) => a.department === t?.department))) && (
          <Empty>No matching services available</Empty>
        )}
        {step === 0 &&
          d.departments
            .filter((dep) => !doc || doc.department === dep.id)
            .map((dep) => (
              <div key={dep.id}>
                <h4>{dep.name}</h4>
                <div className="row">
                  {d.treatments
                    .filter((t) => t.department === dep.id)
                    .map((t) => (
                      <button
                        className="outline"
                        key={t.id}
                        onClick={() => {
                          pick(t.id);
                          set(doc ? 2 : 1);
                        }}
                      >
                        {t.name}
                      </button>
                    ))}
                </div>
              </div>
            ))}
        {step === 1 &&
          d.doctors
            .filter((a) => a.department === t?.department)
            .map((a) => (
              <button
                key={a.id}
                className="line link"
                onClick={() => {
                  choose(a.user_id);
                  next();
                }}
              >
                <Photo doc={a} />
                {a.name} · {money(a.fee)}
              </button>
            ))}
        {step === 2 && (
          <>
            <Field
              label="Visit date"
              type="date"
              min={d.me.today}
              value={on}
              onChange={(e) => change(e.target.value)}
            />
            <div className="row">
              {Array.from({ length: 7 }, (_, i) => shift(d.me.today, i)).map(
                (s) => (
                  <Button
                    key={s}
                    className={s === on ? "" : "outline"}
                    onClick={() => change(s)}
                  >
                    {date(s).slice(0, 6)}
                  </Button>
                ),
              )}
            </div>
          </>
        )}
        {step === 3 &&
          (slots.isPending ? (
            <div className="skeleton" />
          ) : !slots.data?.length ? (
            <Empty>No working hours on this day. Try another date.</Empty>
          ) : (
            ["Morning", "Afternoon", "Evening"].map((label, i) => (
              <div key={label}>
                <h4>{label}</h4>
                <div className="row">
                  {slots.data
                    .filter((s) => {
                      return (
                        (Number(hour(s.starts).slice(0, 2)) < 12
                          ? 0
                          : Number(hour(s.starts).slice(0, 2)) < 17
                            ? 1
                            : 2) === i
                      );
                    })
                    .map((s) => (
                      <Button
                        key={s.starts}
                        disabled={s.status !== "Available"}
                        className={starts === s.starts ? "" : "outline"}
                        onClick={() => slot(s.starts)}
                      >
                        {hour(s.starts)} {starts === s.starts ? "Selected" : ""}{" "}
                        {s.status !== "Available" && s.status}
                      </Button>
                    ))}
                </div>
              </div>
            ))
          ))}
        {step === 4 && (
          <textarea
            placeholder="Tell your doctor what brings you in"
            value={reason}
            onChange={(e) => why(e.target.value)}
          />
        )}
        {step === 5 && (
          <>
            <p>
              {d.me.name} · {t?.name}
            </p>
            <h3>{doc?.name}</h3>
            <p>
              {date(on)} at {hour(starts)}
            </p>
            <p>{reason}</p>
          </>
        )}
        {step === 6 && (
          <>
            <p>Demonstration only. No real money will be transferred.</p>
            {["HOSPITAL", "ONLINE"].map((m) => (
              <button
                key={m}
                className={method === m ? "" : "outline"}
                onClick={() => pay(m)}
              >
                {m === "HOSPITAL"
                  ? "Pay at hospital"
                  : "Simulated online payment"}
              </button>
            ))}
          </>
        )}
        <div className="row spread">
          {step > (old ? 2 : 0) && (
            <button
              className="link"
              onClick={() => {
                slot(step === 3 ? "" : starts);
                set(
                  old && step === 5
                    ? 3
                    : step === 2 && params.get("doctor")
                      ? 0
                      : step - 1,
                );
                if (step === 1 || (step === 2 && !params.get("doctor")))
                  choose(0);
              }}
            >
              Back
            </button>
          )}
          {step >= 2 && (
            <Button
              disabled={
                busy ||
                !on ||
                on < d.me.today ||
                (step === 3 && !starts) ||
                (step === 4 && !reason.trim())
              }
              onClick={
                step === 6 || (old && step === 5)
                  ? confirm
                  : old && step === 3
                    ? () => set(5)
                    : next
              }
            >
              {step === 6 || (old && step === 5) ? "Confirm" : "Continue"}
              <ArrowRight />
            </Button>
          )}
        </div>
      </section>
      <Panel title="Visit summary">
        <CalendarDays />
        <p>{t?.name || "Choose treatment"}</p>
        {doc && (
          <>
            <Photo doc={doc} />
            <h3>{doc.name}</h3>
            <p>
              {doc.specialty} ·{" "}
              {money(
                old
                  ? d.payments.find((p) => p.appointment === old.id)?.amount
                  : doc.fee,
              )}
            </p>
          </>
        )}
        <p>
          {date(on)} {hour(starts)}
        </p>
      </Panel>
    </div>
  );
}
