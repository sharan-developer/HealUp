import {
  House,
  Stethoscope,
  HeartPulse,
  CalendarPlus,
  CalendarDays,
  History,
  Pill,
  Wallet,
  Bell,
  UserRound,
  Clock,
  ClipboardPen,
  CalendarOff,
  Building2,
  RefreshCw,
  ChartColumn,
  Activity,
  ScrollText,
  Settings,
} from "lucide-react";
export const menu = {
  dashboard: ["Overview", House],
  doctors: ["Find doctors", Stethoscope],
  treatments: ["Treatments", HeartPulse],
  book: ["Book appointment", CalendarPlus],
  appointments: ["My appointments", CalendarDays],
  records: ["Medical history", History],
  prescriptions: ["Prescriptions", Pill],
  payments: ["Payments", Wallet],
  notifications: ["Notifications", Bell],
  profile: ["Profile settings", UserRound],
  today: ["Today’s visits", CalendarDays],
  history: ["Appointment history", History],
  schedule: ["My schedule", Clock],
  write: ["Write prescription", ClipboardPen],
  leave: ["Leave management", CalendarOff],
  departments: ["Departments", Building2],
  rescheduling: ["Rescheduling centre", RefreshCw],
  analytics: ["Analytics", ChartColumn],
  monitoring: ["Monitoring", Activity],
  audit: ["Audit logs", ScrollText],
  settings: ["Settings", Settings],
};
export const paths = {
  PATIENT:
    "dashboard doctors treatments book appointments records prescriptions payments",
  DOCTOR: "dashboard today history schedule records write leave",
  SUPER_ADMIN:
    "dashboard doctors departments treatments appointments leave rescheduling analytics payments monitoring audit settings",
};
export const title = (role, page) =>
  ({
    SUPER_ADMIN: {
      doctors: "Manage doctors",
      appointments: "All appointments",
      leave: "Leave approvals",
    },
    DOCTOR: { records: "Patient records" },
  })[role]?.[page] || menu[page]?.[0];
