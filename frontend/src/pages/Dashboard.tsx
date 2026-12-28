import { useState } from "react";
import {
  Bar,
  BarChart,
  ResponsiveContainer,
  CartesianGrid,
  XAxis,
  YAxis,
  Tooltip,
} from "recharts";
import { motion } from "framer-motion";
import { CalendarPlus, ArrowUpRight, Bell } from "lucide-react";
import { usePortal } from "../context/Portal";
import { Visit, Records, Payments } from "./Visits";
import { balance } from "./Leave";
import {
  Panel,
  Stats,
  Field,
  Empty,
  Photo,
  Button,
  Select,
} from "../components/Common";
import { day, date, hour, money, shift, match } from "../utils/date";
export function Notices({ short = false }) {
  const { d, q, save, go } = usePortal();
  const rows = d.notifications.filter((a) => match(q, a.message));
  return (
    <Panel
      title="Notifications"
      link={short && "notifications"}
      action={
        !short &&
        rows.some((a) => !a.seen) && (
          <button
            className="link"
            onClick={() => save("/notifications/0", {}, "put")}
          >
            Mark all read
          </button>
        )
      }
    >
      {rows.slice(0, short ? 3 : undefined).map((a) => (
        <motion.div layout key={a.id} className="line spread">
          <button
            className="link"
            onClick={async () => {
              if (!a.seen) await save("/notifications/" + a.id, {}, "put");
              go(a.page);
            }}
          >
            <Bell />
            {a.message}
          </button>
          {!a.seen && (
            <button
              className="outline"
              onClick={() => save("/notifications/" + a.id, {}, "put")}
            >
              Mark read
            </button>
          )}
        </motion.div>
      ))}
      {!rows.length && <Empty />}
    </Panel>
  );
}
function Chart({ title, rows, label, amount = false }) {
  const map = new Map<string, number>();
  for (let x of rows) {
    const k = label(x);
    map.set(k, (map.get(k) || 0) + (amount ? Number(x.amount) : 1));
  }
  const data = [...map].map(([name, total]) => ({ name, total }));
  return (
    <motion.section
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
    >
      <h3>{title}</h3>
      {data.length ? (
        <ResponsiveContainer width="100%" height={230}>
          <BarChart
            data={data}
            margin={{ top: 20, right: 16, bottom: 36, left: -12 }}
          >
            <CartesianGrid stroke="var(--line)" vertical={false} />
            <XAxis
              dataKey="name"
              fontSize={10}
              angle={-25}
              textAnchor="end"
              tickFormatter={(s) => s.replaceAll("_", " ").slice(0, 17)}
            />
            <YAxis fontSize={11} allowDecimals={false} />
            <Tooltip
              contentStyle={{
                background: "var(--surface)",
                color: "var(--text)",
              }}
            />
            <Bar
              dataKey="total"
              fill="var(--secondary)"
              radius={[5, 5, 0, 0]}
            />
          </BarChart>
        </ResponsiveContainer>
      ) : (
        <Empty>No activity in this range</Empty>
      )}
    </motion.section>
  );
}
export function Analytics() {
  const { d, go } = usePortal(),
    today = d.me.today;
  const [range, set] = useState("Last 7 days"),
    [from, start] = useState(shift(today, -6)),
    [to, end] = useState(today);
  const within = (s) => day(s) >= from && day(s) <= to,
    rows = d.appointments.filter((a) => within(a.starts)),
    paid = d.payments
      .filter((a) => a.paid_at && within(a.paid_at))
      .sort((a, b) => a.paid_at.localeCompare(b.paid_at)),
    completed = rows.filter((a) => a.status === "COMPLETED");
  const pending = d.leaves.filter((a) => a.status === "PENDING").length;
  return (
    <>
      <Stats
        items={{
          Patients: d.analytics,
          "Active doctors": d.doctors.filter((a) => a.active).length,
          "Visits today": d.appointments.filter((a) => day(a.starts) === today)
            .length,
          "On leave": d.leaves.filter(
            (a) =>
              a.status === "APPROVED" && a.starts <= today && a.ends >= today,
          ).length,
        }}
      />
      <div className="banner row spread">
        <div>
          <small>WORKFORCE PLANNING</small>
          <h2>{pending} pending leave request{pending === 1 ? "" : "s"}</h2>
        </div>
        <button onClick={() => go("leave")}>
          Review impact <ArrowUpRight />
        </button>
      </div>
      <div className="filters">
        <Select
          label="Report period"
          items={["Today", "Last 7 days", "Last 30 days", "Custom"]}
          empty=""
          value={range}
          onChange={(e) => {
            let v = e.target.value;
            set(v);
            if (v !== "Custom") {
              start(
                shift(
                  today,
                  v === "Today" ? 0 : v === "Last 7 days" ? -6 : -29,
                ),
              );
              end(today);
            }
          }}
        />
        {range === "Custom" && (
          <>
            <Field
              label="From"
              type="date"
              max={to}
              value={from}
              onChange={(e) => start(e.target.value)}
            />
            <Field
              label="Through"
              type="date"
              min={from}
              value={to}
              onChange={(e) => end(e.target.value)}
            />
          </>
        )}
      </div>
      <Stats
        items={{
          Completed: completed.length,
          Pending: rows.filter((a) =>
            [
              "BOOKED",
              "CHECKED_IN",
              "IN_CONSULTATION",
              "RESCHEDULE_REQUIRED",
            ].includes(a.status),
          ).length,
          "Payments received": money(
            paid.reduce((s, a) => s + Number(a.amount), 0),
          ),
        }}
      />
      <div className="grid2">
        <Chart
          title="Daily appointments"
          rows={rows}
          label={(a) => date(a.starts).slice(0, 6)}
        />
        <Chart
          title="Department visits"
          rows={completed}
          label={(a) => a.department_name}
        />
        <Chart
          title="Consultations by doctor"
          rows={completed}
          label={(a) => a.clinician}
        />
        <Chart title="Appointment status" rows={rows} label={(a) => a.status} />
        <Chart
          title="Payments · INR"
          rows={paid}
          amount
          label={(a) => date(a.paid_at).slice(0, 6)}
        />
        <Notices short />
      </div>
    </>
  );
}
export default function Dashboard() {
  const { d, go } = usePortal(),
    today = d.me.today,
    visits = d.appointments.filter((a) => day(a.starts) === today),
    open = visits.filter((a) =>
      ["BOOKED", "CHECKED_IN", "IN_CONSULTATION"].includes(a.status),
    ),
    upcoming = d.appointments.filter(
      (a) =>
        a.status === "BOOKED" && a.starts >= d.me.local_time.replace(" ", "T"),
    ),
    next =
      d.appointments.find((a) =>
        ["CHECKED_IN", "IN_CONSULTATION", "RESCHEDULE_REQUIRED"].includes(
          a.status,
        ),
      ) || upcoming[0];
  if (d.me.role === "SUPER_ADMIN") return <Analytics />;
  if (d.me.role === "DOCTOR")
    return (
      <>
        <Stats
          items={{
            Today: visits.length,
            Completed: visits.filter((a) => a.status === "COMPLETED").length,
            Pending: open.length,
            "Leave left": balance(d, d.me.id),
          }}
        />
        <div className="split">
          <Panel title="Today’s timeline" link="today">
            {visits.map((a) => (
              <Visit key={a.id} a={a} />
            ))}
            {!visits.length && <Empty />}
          </Panel>
          <div className="stack">
            <Panel title="Next patient">
              <h2>
                {open.find((a) => a.status === "CHECKED_IN")?.patient_name ||
                  open.find((a) => a.status === "IN_CONSULTATION")?.patient_name ||
                  upcoming[0]?.patient_name ||
                  "No visits"}
              </h2>
            </Panel>
            <Panel title="Upcoming" link="history">
              {!upcoming.length && <Empty>No upcoming appointments</Empty>}
              {upcoming.slice(0, 4).map((a) => (
                <p key={a.id}>
                  {date(a.starts)} · {hour(a.starts)} · {a.patient_name}
                </p>
              ))}
            </Panel>
            <Notices short />
          </div>
        </div>
      </>
    );
  return (
    <>
      <div className="banner">
        <div className="row spread">
          <small>YOUR NEXT VISIT</small>
          <Button onClick={() => go("book")}>
            <CalendarPlus /> Book appointment
          </Button>
        </div>
        {next ? <Visit a={next} /> : <h2>No upcoming visits</h2>}
      </div>
      <div className="grid2">
        <Records rx short />
        <Payments short />
        <Records short />
        <Notices short />
      </div>
    </>
  );
}
