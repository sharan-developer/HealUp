import { useQueries } from "@tanstack/react-query";
import { get } from "../services/api";
import { usePortal } from "../context/Portal";
import { shift } from "../utils/date";
export function useOpenings() {
  const { d } = usePortal();
  return useQueries({
    queries: d.doctors.map((doc) => ({
      queryKey: ["next", doc.user_id, d.me.today],
      staleTime: 30000,
      queryFn: async () => {
        for (let i = 0; i < 8; i++) {
          const slots = await get("/schedules/slots", {
            doctor: doc.user_id,
            date: shift(d.me.today, i),
          });
          const next = slots.find((s) => s.status === "Available");
          if (next) return next.starts;
        }
        return null;
      },
    })),
  });
}
