# Delivery log · 27 December 2026

## Phase results

1. Inspected the empty workspace and ports before setup. An isolated Windows MySQL 8.0.46 process used 3307. The existing 3306 installation was left intact. Spring authentication compiled using JDK 25 with release 21. Flyway migrated two new schemas. Cookie login and a scoped dashboard returned live data.
2. Created catalog, profile, doctor and working-hour APIs. Compiled with the booking layer. A later workflow created an account, logged in, defined a weekly shift and discovered the doctor as a patient.
3. Implemented overlap checks, generated slots and transaction locking. The JUnit race test verified exactly one successful service call and one HTTP 409 exception. The test maps success to 201. It exercises two threads against MySQL at the service boundary.
4. Implemented clinical progression and prescription history. An isolated workflow moved a seeded appointment through check-in, consultation and completion, then downloaded its PDF as the assigned patient.
5. Approved leave in the test database and proposed a replacement. The patient accepted in Chromium and the visit moved off the original schedule. The integration suite covered rejection, overlapping leave, leave limits and stale conflicting proposals.
6. Implemented payment simulation, analytics, audit and notifications. Verified a server timestamp and notifications after payment. Confirmed patient access to administrative analytics was forbidden.
7. Verified queue ticket assignment, client PDF download and persisted notifications. SMTP was left unconfigured. External email delivery was not tested.
8. Formatted sources, compiled TypeScript, built production assets, ran integration and browser suites, launched Docker Desktop and built the Java 21, MySQL 8.4 and Nginx stack. Restarted the database and backend. Verified 84 visits and the previous sign-in audit row remained. The temporary local test instance was retired.

## Verification scope

- Maven ran six tests twice with zero failures. Docker packaging skips the database suite because it needs a running dedicated test database.
- Playwright ran all three portal checks on Vite and again on Nginx at 1440, 1280, 820 and 390 CSS pixels. Each route was opened and checked for overflow, browser exceptions and unexpected request errors. Inspected representative screenshots. These checks do not prove every interaction or accessibility behavior.
- One additional Playwright workflow combined real HTTP requests and browser clicks against an isolated dev server. It covered onboarding, booking, payment, leave, replacement acceptance, queue progression and prescription download. This ran before final presentation refinements.
- Checked Swagger UI, OpenAPI JSON, Nginx forwarding and Workbench SQL through the MySQL CLI. Parsed the 25-request Postman collection as JSON. Workbench and Postman GUI imports were not exercised.
- Demo deployment uses the generated .env and persistent Compose volume. See README for tests and known limitations.

## Appointment reminders

Added the V2 migration, per-visit revision queue, patient preference, after-commit delivery and a one-minute worker. Applied V2 to the running deployment with 44 accounts, 85 visits and 85 history rows before and after. Existing MySQL remained healthy. No external SMTP credentials were configured.

Maven passed 12 tests on isolated MySQL. Playwright passed the isolated registration-to-prescription workflow including preference persistence and the three deployed portal checks. Local SMTP captured confirmations, a reschedule, a cancellation and the dev reminder at 22:11 IST for 22:13. Verified the mobile email and patient profile layout. Gmail inbox delivery requires credentials and was not exercised. See docs/EMAIL_REMINDERS.md.
