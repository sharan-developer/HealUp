export const day = (s: string) => s?.slice(0, 10);
export const date = (s: string) =>
  s
    ? new Date(day(s) + "T12:00").toLocaleDateString("en-IN", {
        day: "numeric",
        month: "short",
        year: "numeric",
      })
    : "—";
export const hour = (s: string) => s?.slice(11, 16);
export const shift = (s: string, i: number) =>
  new Date(Date.parse(day(s)) + i * 86400000).toISOString().slice(0, 10);
export const money = (n: number | string) => "₹" + Number(n).toLocaleString("en-IN");
export const match = (q: string, ...values: unknown[]) =>
  values.join(" ").toLowerCase().includes(q.trim().toLowerCase());
