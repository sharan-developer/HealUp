import { test, expect } from "@playwright/test";
test.use({ launchOptions: { executablePath: process.env.BROWSER_EXE } });
test.skip(!process.env.QA_API, "Requires isolated seeded database");
test("registration, doctor onboarding, payment, leave, queue and prescription", async ({
  browser,
}) => {
  test.setTimeout(120000);
  const origin = process.env.FRONTEND || "http://localhost:5173",
    api = process.env.QA_API + "/api",
    password = "Vitalis!26";
  const pages: any[] = [];
  async function open() {
    const p = await browser.newPage();
    pages.push(p);
    await p.route("**/api/**", (route) =>
      route.continue({
        url: route
          .request()
          .url()
          .replace(origin + "/api", api),
      }),
    );
    await p.goto(origin);
    return p;
  }
  async function request(p, path, body?: object, method = "POST") {
    const r = p.request,
      token = (await (await r.get(api + "/auth/csrf")).json()).token;
    const res = body
      ? await r.fetch(api + path, {
          method,
          headers: { "X-XSRF-TOKEN": token },
          data: body,
        })
      : await r.get(api + path);
    expect(res.ok(), path + " " + res.status()).toBeTruthy();
    const text = await res.text();
    return text ? JSON.parse(text).data : null;
  }
  const login = async (email) => {
    const p = await open();
    await request(p, "/auth/login", { email, password });
    return p;
  };
  const admin = await login("admin@vitalis.test");
  const key = Date.now(),
    email = key + "@healup.test",
    name = "Dr. Test " + key;
  const data = await request(admin, "/dashboard");
  const dept = data.departments.find((x) => x.name === "Cardiology");
  await request(admin, "/admin/doctors", {
    name,
    email,
    password,
    department: dept.id,
    specialty: "Cardiology",
    qualification: "MD",
    experience: 10,
    fee: 899,
    active: true,
  });
  const doctor = await login(email);
  const who = (await request(doctor, "/dashboard")).me;
  const tomorrow = new Date(Date.parse(who.today) + 86400000);
  await request(
    doctor,
    "/schedules",
    [
      {
        weekday: tomorrow.getUTCDay() || 7,
        start: "08:00",
        end: "13:00",
        minutes: 30,
        breaks: [],
      },
    ],
    "PUT",
  );
  const p = await open();
  await p.getByText("Create an account").click();
  const address = "new" + email;
  for (const [k, v] of Object.entries({
    name: "Demo User",
    phone: "9999999999",
    dob: "2000-01-01",
    email: address,
    password,
    confirm: password,
  }))
    await p.locator("[name=" + k + "]").fill(v);
  await p.getByRole("button", { name: "Create account" }).click();
  await expect(p.locator(".content")).toBeVisible();
  await p.goto(origin + "/patient/profile");
  const reminderSwitch = p.getByRole("checkbox", {
    name: "Appointment reminder emails",
  });
  await expect(reminderSwitch).toBeChecked();
  await reminderSwitch.uncheck();
  await expect(p.getByText("Email preferences saved")).toBeVisible();
  await p.reload();
  await expect(reminderSwitch).not.toBeChecked();
  await reminderSwitch.check();
  await expect(p.getByText("Email preferences saved")).toBeVisible();
  expect((await request(p, "/patients/me")).reminder_emails).toBe(true);
  await request(p, "/auth/logout", {});
  await request(p, "/auth/login", { email: address, password });
  await p.goto(origin + "/patient/doctors");
  await p.getByPlaceholder("Search portal").fill(name);
  await p
    .locator(".cards button")
    .filter({ hasText: "Book visit" })
    .first()
    .click();
  await p.getByText("Heart consultation", { exact: true }).click();
  const date = tomorrow.toISOString().slice(0, 10);
  await p.locator("input[type=date]").fill(date);
  const next = () => p.getByText("Continue", { exact: true }).click();
  await next();
  await p.getByText("08:00", { exact: true }).click();
  await next();
  await p.locator("textarea").fill("Demo appointment");
  await next();
  await next();
  await p.getByText("Simulated online payment", { exact: true }).click();
  await p.getByText("Confirm", { exact: true }).click();
  await expect(
    p.getByText("Appointment confirmed", { exact: true }),
  ).toBeVisible();
  const own = await request(p, "/dashboard");
  expect(own.payments[0].paid_at).toBeTruthy();
  expect(own.notifications.length).toBeGreaterThan(1);
  expect((await request(doctor, "/dashboard")).appointments[0].id).toBe(
    own.appointments[0].id,
  );
  expect((await p.request.get(api + "/analytics")).status()).toBe(403);
  expect((await p.request.post(api + "/payments/1")).status()).toBe(403);
  await request(doctor, "/leaves", {
    starts: date,
    ends: date,
    reason: "Demo",
  });
  const leave = (await request(admin, "/dashboard")).leaves.find(
    (l) => l.doctor === who.id,
  );
  const visit = own.appointments[0].id;
  const options = await request(admin, "/rescheduling/" + visit);
  expect(options.length).toBeGreaterThan(0);
  await request(admin, "/admin/leaves/" + leave.id, {
    approve: true,
    remarks: "Approved",
  });
  const replacement = options.find((x) => x.doctor !== who.id);
  await request(admin, "/rescheduling/" + visit + "/propose", {
    doctor: replacement.doctor,
    starts: replacement.starts,
  });
  await p.goto(origin + "/patient/appointments");
  await p.getByText("Accept", { exact: true }).click();
  await expect(p.getByText("Saved successfully")).toBeVisible();
  expect((await request(p, "/dashboard")).appointments[0].doctor).toBe(
    replacement.doctor,
  );
  expect((await request(doctor, "/dashboard")).appointments).toHaveLength(0);
  const primary = await login("doctor@vitalis.test");
  const a = (await request(primary, "/dashboard")).appointments.find(
    (a) => a.starts.startsWith(who.today) && a.status === "BOOKED",
  );
  expect(a).toBeTruthy();
  const index = +a.ref.split("-").pop()! - 99;
  const patient = await login("patient" + index + "@vitalis.test");
  await request(primary, "/appointments/" + a.id + "/CHECKED_IN", {});
  expect(
    (await request(patient, "/dashboard")).queue[0].ticket,
  ).toBeGreaterThan(0);
  await request(primary, "/appointments/" + a.id + "/IN_CONSULTATION", {});
  await primary.goto(origin + "/doctor/write");
  for (const k of [
    "symptoms",
    "diagnosis",
    "notes",
    "name0",
    "dosage0",
    "frequency0",
    "duration0",
    "instructions0",
  ])
    await primary.locator("[name=" + k + "]").fill("Fictional");
  await primary.getByText("Complete consultation").click();
  await expect(primary.getByText("Consultation completed")).toBeVisible();
  await patient.goto(origin + "/patient/prescriptions");
  const pdf = patient.waitForEvent("download");
  await patient
    .getByText(/PDF · RX/)
    .first()
    .click();
  expect((await pdf).suggestedFilename()).toBe(
    "Prescription-" + a.ref + ".pdf",
  );
  for (const x of pages) await x.close();
});
