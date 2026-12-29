import { test, expect } from "@playwright/test";

const origin = process.env.SWAGGER_ORIGIN || "http://localhost:8080";
test.use({ launchOptions: { executablePath: process.env.BROWSER_EXE } });

test("Swagger exposes concrete resources and signs in with cookies", async ({ page }) => {
  const spec = await (await page.request.get(origin + "/v3/api-docs")).json();
  expect(spec.paths["/api/{kind}"]).toBeUndefined();
  for (const resource of ["doctors", "appointments", "leaves", "payments"]) {
    expect(spec.paths["/api/" + resource].get).toBeDefined();
  }
  expect(spec.paths["/api/auth/csrf"].get.parameters ?? []).toHaveLength(0);
  await page.goto(origin + "/swagger-ui/index.html");
  for (const [id, path] of [
    ["csrf", "/api/auth/csrf"],
    ["login", "/api/auth/login"],
    ["dashboard", "/api/dashboard"],
  ]) {
    const row = page.locator('.opblock[id$="-' + id + '"]');
    await row.locator(".opblock-summary-control").click();
    await row.locator(".try-out__btn").click();
    if (id === "login") {
      await row.locator("textarea").fill(JSON.stringify({
        email: "patient@vitalis.test",
        password: "Vitalis!26",
        portal: "PATIENT",
      }));
    }
    const pending = page.waitForResponse(origin + path);
    await row.locator("button.execute").click();
    const result = await pending;
    expect(result.status()).toBe(200);
    if (id === "dashboard") expect((await result.json()).data.me.role).toBe("PATIENT");
    await row.locator(".opblock-summary-control").click();
  }
});
