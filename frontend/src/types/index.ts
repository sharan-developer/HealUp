export type Row = Record<string, any>;
export type Data = { me: Row; policy: Row; analytics: number } & Record<
  | "appointments"
  | "doctors"
  | "schedules"
  | "departments"
  | "treatments"
  | "prescriptions"
  | "medicines"
  | "payments"
  | "queue"
  | "history"
  | "notifications"
  | "leaves"
  | "audit"
  | "blocks",
  Row[]
>;
