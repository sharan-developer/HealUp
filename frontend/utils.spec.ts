import { expect, test } from "@playwright/test";
import { day, hour, match, money, shift } from "./src/utils/date";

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

test("portal search trims input and matches across fields", () => {
  expect(match("  raO  ", "Dr. Meera", "Rao", null)).toBe(true);
  expect(match("V-100", "Dr. Rao", "V-101")).toBe(false);
  expect(match("", undefined)).toBe(true);
});

test("fees use INR grouping for numeric and decimal string values", () => {
  expect(money(1234567)).toBe("\u20b912,34,567");
  expect(money("850.50")).toBe("\u20b9850.5");
});
