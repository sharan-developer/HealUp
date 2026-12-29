import { useState, useEffect, useRef } from "react";
import { useNavigate, useLocation } from "react-router-dom";
import { motion, AnimatePresence } from "framer-motion";
import {
  Menu,
  Search,
  Bell,
  Sun,
  Moon,
  ChevronDown,
  LogOut,
  PanelLeft,
} from "lucide-react";
import { useQueryClient } from "@tanstack/react-query";
import { paths, title, menu } from "../routes/menu";
import { Context } from "../context/Portal";
import BrandLogo from "../components/BrandLogo";
import { Panel, Field, values } from "../components/Common";
import { api, problem } from "../services/api";
import { brand } from "../config/appConfig";
import { date, match } from "../utils/date";
import Dashboard, { Analytics, Notices } from "../pages/Dashboard";
import Booking, { Directory } from "../pages/patient/Booking";
import { Visits, Write, Records, Payments } from "../pages/Visits";
import { Leave } from "../pages/Leave";
import Monitoring from "../pages/admin/Monitoring";
import { Manage, Settings, Audit } from "../pages/admin/Manage";
import { Schedule } from "../pages/doctor/Schedule";
export default function Shell({ d, logout, dark, theme }) {
  const { me } = d,
    role = me.role,
    admin = role === "SUPER_ADMIN",
    nav = useNavigate(),
    location = useLocation(),
    client = useQueryClient();
  const items = (paths[role] + " notifications profile").split(" "),
    base = "/" + role.toLowerCase().replace("super_", "") + "/",
    page = location.pathname.split("/")[2] || "dashboard";
  const accountButton = useRef<HTMLButtonElement>(null);
  const [savingReminder, setSavingReminder] = useState<boolean | null>(null);
  const [q, search] = useState(""),
    [fold, toggle] = useState(false),
    [mobile, open] = useState(false),
    [profile, drop] = useState(false),
    [toast, tell] = useState("");
  const go = (path) => {
    nav(base + path);
    drop(false);
    open(false);
    search("");
  };
  useEffect(() => {
    if (!location.pathname.startsWith(base) || !items.includes(page))
      nav(base + "dashboard", { replace: true });
    document.title = [title(role, page), brand.name, brand.tagline].join(" | ");
    window.scrollTo(0, 0);
  }, [location.pathname]);
  useEffect(() => {
    const t = setTimeout(() => tell(""), 3800);
    return () => clearTimeout(t);
  }, [toast]);
  async function save(
    url,
    data = {},
    method = "post",
    message = "Saved successfully",
  ) {
    try {
      await api.request({ url, method, data });
      await client.invalidateQueries();
      tell(message);
      return true;
    } catch (e) {
      tell(problem(e));
      return false;
    }
  }
  if (!items.includes(page)) return null;
  const unread = d.notifications.filter((n) => !n.seen).length;
  function render() {
    switch (page) {
      case "dashboard":
        return <Dashboard />;
      case "analytics":
        return <Analytics />;
      case "doctors":
      case "departments":
      case "treatments":
        return admin ? (
          <Manage kind={page} />
        ) : (
          <Directory treatments={page === "treatments"} />
        );
      case "book":
        return <Booking />;
      case "appointments":
      case "today":
      case "history":
        return <Visits page={page} />;
      case "records":
      case "prescriptions":
        return <Records rx={page === "prescriptions"} />;
      case "payments":
        return <Payments />;
      case "write":
        return <Write />;
      case "schedule":
        return <Schedule doctor={me.id} />;
      case "leave":
      case "rescheduling":
        return <Leave centre={page === "rescheduling"} />;
      case "monitoring":
        return admin ? <Monitoring /> : null;
      case "audit":
        return <Audit />;
      case "settings":
        return <Settings />;
      case "notifications":
        return <Notices />;
      case "profile":
        return (
          <Panel title={me.email}>
            <form onSubmit={(e) => save("/profile", values(e), "put")}>
              <Field label="Full name" name="name" defaultValue={me.name} />
              <Field
                label="Phone"
                name="phone"
                defaultValue={me.phone}
                pattern="[+0-9 ]{7,20}"
              />
              <button>Save changes</button>
            </form>
            {role === "PATIENT" && (
              <fieldset>
                <legend>
                  <h3>Notification preferences</h3>
                </legend>
                <label className="row">
                  <input
                    type="checkbox"
                    checked={savingReminder ?? !!me.reminder_emails}
                    disabled={savingReminder !== null}
                    onChange={async (e) => {
                      const enabled = e.target.checked;
                      setSavingReminder(enabled);
                      try {
                        await save(
                          "/patients/me/reminders",
                          { enabled },
                          "put",
                          "Email preferences saved",
                        );
                      } finally {
                        setSavingReminder(null);
                      }
                    }}
                  />
                  Appointment reminder emails
                </label>
                <p>
                  Receive reminders before upcoming visits. Booking
                  confirmations, changes and cancellations are sent separately.
                </p>
              </fieldset>
            )}
            <p>
              {brand.hospital} · {brand.contact}
            </p>
          </Panel>
        );
    }
  }
  return (
    <Context.Provider value={{ d, q, save, go }}>
      <div
        className={"layout " + (fold ? "fold " : "") + (mobile ? "opened" : "")}
      >
        {mobile && <div className="shade" onClick={() => open(false)} />}
        <motion.nav layout aria-label="Portal navigation">
          <BrandLogo compact={fold && !mobile} />
          <small>{role.replace("_", " ")} PORTAL</small>
          {items.map((k) => {
            const Icon = menu[k][1];
            return (
              <button
                key={k}
                aria-label={title(role, k)}
                aria-current={k === page ? "page" : undefined}
                title={title(role, k)}
                className={k === page ? "active" : ""}
                onClick={() => go(k)}
              >
                <Icon />
                <span>{title(role, k)}</span>
              </button>
            );
          })}
          <button aria-label="Sign out" onClick={logout}>
            <LogOut />
            <span>Sign out</span>
          </button>
        </motion.nav>
        <main>
          <header>
            <BrandLogo compact />
            <button
              aria-label="Navigation"
              className="ghost"
              onClick={() =>
                window.innerWidth <= 900 ? open(!mobile) : toggle(!fold)
              }
            >
              <PanelLeft />
            </button>
            <div className="search">
              <Search />
              <input
                aria-label="Search portal"
                onKeyDown={(event) => {
                  if (event.key === "Escape") search("");
                }}
                placeholder="Search portal"
                value={q}
                onChange={(e) => search(e.target.value)}
              />
              {q && (
                <div className="dropdown">
                  {items
                    .filter((k) => match(q, title(role, k)))
                    .map((k) => (
                      <button key={k} onClick={() => go(k)}>
                        {title(role, k)}
                      </button>
                    ))}
                  {d.appointments
                    .filter((a) => match(q, a.patient_name, a.clinician, a.ref))
                    .slice(0, 3)
                    .map((a) => (
                      <button
                        key={a.id}
                        onClick={() => {
                          go(role === "DOCTOR" ? "history" : "appointments");
                          search(a.ref);
                        }}
                      >
                        {a.ref} · {a.clinician}
                      </button>
                    ))}
                  {role === "PATIENT" && (
                    <button
                      onClick={() => {
                        go("doctors");
                        search(q);
                      }}
                    >
                      Find doctors
                    </button>
                  )}
                  <button onClick={() => search("")}>Clear search</button>
                </div>
              )}
            </div>
            <button
              aria-label="Change theme"
              aria-pressed={dark}
              className="ghost"
              onClick={() => theme(!dark)}
            >
              {dark ? <Sun /> : <Moon />}
            </button>
            <button
              aria-label="Notifications"
              aria-description={unread + " unread"}
              className="ghost"
              onClick={() => go("notifications")}
            >
              <Bell />
              {unread > 0 && <sup>{unread}</sup>}
            </button>
            <div
              className="relative"
              onKeyDown={(event) => {
                if (event.key === "Escape" && profile) {
                  drop(false);
                  accountButton.current?.focus();
                }
              }}
              onBlur={(event) => {
                if (!event.currentTarget.contains(event.relatedTarget)) drop(false);
              }}
            >
              <button
                ref={accountButton}
                className="ghost"
                aria-expanded={profile}
                aria-label="Account"
                onClick={() => drop(!profile)}
              >
                <b className="avatar">
                  {me.name
                    .split(" ")
                    .slice(-2)
                    .map((s) => s[0])
                    .join("")}
                </b>
                <span>{me.name}</span>
                <ChevronDown />
              </button>
              {profile && (
                <div className="dropdown right">
                  <button onClick={() => go("profile")}>My profile</button>
                  <button onClick={logout}>Sign out</button>
                </div>
              )}
            </div>
          </header>
          <motion.article
            className="content"
            key={location.pathname + location.search}
            initial={{ opacity: 0, y: 7 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ staggerChildren: 0.06 }}
          >
            <div className="row spread">
              <div>
                <small>
                  <button className="link" onClick={() => go("dashboard")}>
                    {brand.name}
                  </button>{" "}
                  / {title(role, page)}
                </small>
                <h1>
                  {page === "dashboard"
                    ? "Welcome, " + me.name.replace("Dr. ", "").split(" ")[0]
                    : title(role, page)}
                </h1>
              </div>
              <p>{date(me.today)} · Demo</p>
            </div>
            {render()}
          </motion.article>
        </main>
        <AnimatePresence>
          {toast && (
            <motion.div
              key={toast}
              role="status"
              className="toast"
              initial={{ y: 10 }}
              animate={{ y: 0 }}
              exit={{ opacity: 0 }}
            >
              {toast}
            </motion.div>
          )}
        </AnimatePresence>
      </div>
    </Context.Provider>
  );
}
