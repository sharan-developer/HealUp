import { test, expect } from "@playwright/test";

const origin = process.env.FRONTEND || "http://localhost:5173";
test.use({ launchOptions: { executablePath: process.env.BROWSER_EXE } });

test("Monitoring shows live aggregate metrics only to Super Admin", async ({ page }) => {
  const url = origin + "/api/admin/monitoring";
  expect((await page.request.get(url)).status()).toBe(401);
  for (const role of ["patient", "doctor", "admin"]) {
    await page.context().clearCookies();
    await page.goto(origin + "/" + role + "/login");
    await page.locator("[name=email]").fill(role + "@vitalis.test");
    await page.locator("[name=password]").fill("Vitalis!26");
    await page.getByRole("button", { name: "Sign in" }).click();
    await expect(page).toHaveURL(origin + "/" + role + "/dashboard");
    if (role !== "admin") {
      expect((await page.request.get(url)).status()).toBe(403);
      await expect(page.locator("nav").getByText("Monitoring")).toHaveCount(0);
    }
  }
  const snapshot = (await (await page.request.get(url)).json()).data;
  expect(snapshot.database).toBe("UP");
  expect(snapshot.requests).toBeGreaterThan(0);
  expect(snapshot.maxConnections).toBeGreaterThan(0);
  expect(snapshot.heapUsed).toBeGreaterThan(0);
  await page.locator("nav").getByText("Monitoring").click();
  await expect(page.getByText("Connected", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Refresh", exact: true }).click();
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(page.getByText("Active DB connections")).toBeVisible();
  await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
});
