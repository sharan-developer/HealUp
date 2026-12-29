import { test, expect } from "@playwright/test";

const origin = process.env.FRONTEND || "http://localhost:5173";
const endpoint = origin + "/api/admin/application-logs";
test.use({ launchOptions: { executablePath: process.env.BROWSER_EXE } });

test("Application logs are admin-only and searchable by level", async ({ page }) => {
  expect((await page.request.get(endpoint)).status()).toBe(401);
  for (const role of ["patient", "doctor", "admin"]) {
    await page.context().clearCookies();
    await page.goto(origin + "/" + role + "/login");
    await page.locator("[name=email]").fill(role + "@vitalis.test");
    await page.locator("[name=password]").fill("Vitalis!26");
    await page.getByRole("button", { name: "Sign in" }).click();
    await expect(page).toHaveURL(origin + "/" + role + "/dashboard");
    if (role !== "admin") expect((await page.request.get(endpoint)).status()).toBe(403);
  }
  await page.goto(origin + "/admin/audit");
  await page.getByRole("button", { name: "Application logs" }).click();
  const table = page.getByRole("table", { name: "Application logs" });
  await expect(table).toContainText("Login successful for role: SUPER_ADMIN");
  await page.getByLabel("Log level").selectOption("INFO");
  await expect(table).not.toContainText("Processing login request");
  await expect(table).not.toContainText("@vitalis.test");
  await page.getByRole("button", { name: "Account activity" }).click();
  await expect(table).toHaveCount(0);
});
