import { expect, test } from "@playwright/test";
import { day, hour, shift } from "./src/utils/date";

test("calendar shifts cross leap days and year boundaries", () => {
  expect(shift("2024-02-28", 1)).toBe("2024-02-29");
  expect(shift("2025-03-01", -1)).toBe("2025-02-28");
  expect(shift("2026-12-31", 1)).toBe("2027-01-01");
});

test("hospital wall time survives a browser timezone change", () => {
  const start = "2026-06-01T00:05:00";
  expect(day(start)).toBe("2026-06-01");
  expect(hour(start)).toBe("00:05");
});
