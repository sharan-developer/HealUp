import { test, expect } from "@playwright/test";
import { brand } from "./src/config/appConfig";
const origin = process.env.FRONTEND || "http://localhost:5173";
test.use({ launchOptions: { executablePath: process.env.BROWSER_EXE } });
test("portal selection on mobile and mismatched credentials", async ({
  page,
}) => {
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto(origin);
  await expect(page.getByText("Create an account")).toBeVisible();
  for (const role of ["Doctor", "Admin"]) {
    await page.getByRole("button", { name: role, exact: true }).click();
    await expect(page.getByText("Create an account")).toHaveCount(0);
    await expect(
      page.getByRole("heading", { name: role + " login" }),
    ).toBeVisible();
    expect(
      await page.evaluate(() => document.documentElement.scrollWidth),
    ).toBeLessThanOrEqual(360);
  }
  await page.locator("[name=email]").fill("patient@vitalis.test");
  await page.locator("[name=password]").fill("Vitalis!26");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByRole("alert")).toContainText("another portal");
  expect((await page.request.get(origin + "/api/dashboard")).status()).toBe(
    401,
  );
  await page.getByRole("button", { name: "Patient", exact: true }).click();
  await expect(page.locator("[name=password]")).toHaveValue("");
});
for (const [role, pages] of Object.entries({
  patient:
    "dashboard doctors treatments book appointments records prescriptions payments notifications profile",
  doctor:
    "dashboard today history schedule records write leave notifications profile",
  admin:
    "dashboard doctors departments treatments appointments leave rescheduling analytics payments audit settings notifications profile",
})) {
  test(role + " portal", async ({ page }, info) => {
    test.setTimeout(120000);
    const errors: string[] = [];
    page.on("pageerror", (e) => errors.push(e.message));
    page.on("response", (r) => {
      if (r.status() >= 400 && r.status() !== 401)
        errors.push(r.url() + " " + r.status());
    });
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto(origin + "/" + role + "/login");
    await expect(
      page.locator(".portal-options [aria-pressed=true]"),
    ).toHaveText(role[0].toUpperCase() + role.slice(1));
    await expect(page.locator(".auth aside .logo img")).toHaveAttribute(
      "src",
      brand.logo,
    );
    await expect(page).toHaveTitle(new RegExp(brand.name));
    await page.locator("[name=email]").fill(role + "@vitalis.test");
    await page.locator("[name=password]").fill("Vitalis!26");
    if (role === "patient")
      await page.screenshot({ path: info.outputPath("login.jpg") });
    await page.getByRole("button", { name: "Sign in" }).click();
    await expect(page.locator(".content")).toBeVisible({ timeout: 15000 });
    await expect(page).toHaveURL(origin + "/" + role + "/dashboard");
    await expect(page.locator("nav .logo img")).toHaveAttribute(
      "src",
      brand.logo,
    );
    await expect(page.locator("link[rel=icon]")).toHaveAttribute(
      "href",
      /^data:image\/png/,
    );
    await page.getByLabel("Navigation", { exact: true }).click();
    await expect(page.locator("nav .logo img")).toHaveAttribute(
      "src",
      /^data:image\/png/,
    );
    await page.getByLabel("Navigation", { exact: true }).click();
    const account = page.getByRole("button", { name: "Account", exact: true });
    await account.click();
    await expect(account).toHaveAttribute("aria-expanded", "true");
    await page.keyboard.press("Escape");
    await expect(account).toBeFocused();
    await expect(account).toHaveAttribute("aria-expanded", "false");
    const search = page.getByLabel("Search portal");
    await search.fill("demo");
    await search.press("Escape");
    await expect(search).toHaveValue("");
    const theme = page.getByLabel("Change theme");
    await theme.click();
    await expect(theme).toHaveAttribute("aria-pressed", "true");
    await theme.click();
    for (const key of pages.split(" ")) {
      await page.goto(origin + "/" + role + "/" + key);
      await expect(page.locator(".content")).toBeVisible();
      await expect(page.locator('nav [aria-current="page"]')).toHaveCount(1);
      await page.waitForTimeout(350);
      if (key === "dashboard" || key === "leave" || key === "doctors")
        await page.screenshot({ path: info.outputPath(key + ".jpg") });
      for (const width of [1440, 1280, 820, 390]) {
        await page.setViewportSize({ width, height: 850 });
        await page.waitForTimeout(75);
        if (width === 390 && key === "dashboard")
          await page.screenshot({ path: info.outputPath("mobile.jpg") });
        if (
          await page.evaluate(
            () => document.documentElement.scrollWidth > innerWidth + 1,
          )
        )
          errors.push(key + " overflow " + width);
      }
      await page.setViewportSize({ width: 1440, height: 900 });
    }
    expect(errors).toEqual([]);
  });
}

test("login validation and password visibility", async ({ page }) => {
  await page.goto(origin + "/patient/login");
  const email = page.locator("[name=email]");
  const password = page.locator("[name=password]");
  await expect(password).toHaveAttribute("autocomplete", "current-password");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(email).toHaveAttribute("aria-invalid", "true");
  await expect(email).toHaveAccessibleDescription("Enter a valid email address");
  await page.getByRole("button", { name: "Show password" }).click();
  await expect(password).toHaveAttribute("type", "text");
  await page.getByRole("button", { name: "Hide password" }).click();
  await expect(password).toHaveAttribute("type", "password");
  await page.getByText("Create an account").click();
  await expect(password).toHaveAttribute("autocomplete", "new-password");
});
