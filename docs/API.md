# API guide

## Using Swagger UI

1. Open [HealUp Swagger UI](http://localhost:8080/swagger-ui/index.html) and expand Authentication.
2. Open GET /api/auth/csrf and choose **Try it out** → **Execute**. The browser stores the CSRF cookie.
3. Execute POST /api/auth/login with the email, password and matching portal from [the demo accounts](../README.md#sign-in). Use PATIENT, DOCTOR or SUPER_ADMIN. The example credentials are placeholders.
4. Under Profile and notifications execute GET /api/dashboard. Check data.me.role to verify your session. The HttpOnly session cookie is sent automatically. No bearer token is needed.
5. Execute POST /api/auth/logout before switching accounts. This signs out the account across sessions. Use an isolated browser profile if you also have the app open.

The UI and [JSON specification](http://localhost:8080/v3/api-docs) use the live backend. Mutations persist and can send emails. For a read-only tour try GET /api/doctors, GET /api/treatments and GET /api/appointments. Use the same hostname throughout.

Open [Swagger](http://localhost:8080/swagger-ui/index.html) or import [the Postman collection](HealUp.postman_collection.json). Use one cookie jar per user. Send CSRF first. Postman saves the returned token into the collection and keeps cookies automatically. Send one login request. Repeat CSRF after clearing cookies. Use the same host name throughout. For the browser, all calls use relative /api URLs.

GET /api/auth/csrf returns a token. Include it as X-XSRF-TOKEN with the matching XSRF-TOKEN cookie on every write. POST /api/auth/register accepts name, phone, dob, email and password for a new patient. POST /api/auth/login accepts email, password and an optional portal value (PATIENT, DOCTOR or SUPER_ADMIN). The web forms send the selected portal. A mismatch returns 401 before a session cookie is issued. Omitting portal preserves compatibility with existing clients. Each issues an HttpOnly session cookie. POST /api/auth/logout invalidates all sessions for that account.

Reads return a data field except the CSRF handshake. Action responses may have an empty body. The role-scoped dashboard is the frontend read model. List endpoints support page (zero-based), size (1–200), search and sort (ascending field name, text comparison). The demo filters projected rows in memory. Dates use YYYY-MM-DD and appointment times use local ISO timestamps without an offset.

### Verify a sign-in with Postman

1. Import the collection, select the local base URL and enable the cookie jar.
2. Run CSRF and check the handshake assertion in Test Results. The request stores the response token as a collection variable.
3. Run one Login request. Its assertion checks the expected role and HTTP status. Use the dashboard request to inspect the resulting portal.
4. To exercise the role check, sign out and change only the portal field of the patient login body to DOCTOR. Expect HTTP 401. Restore the original body before running the normal success assertion again.
5. Run Logout and clear the cookie jar before changing accounts. Avoid running the entire collection on a shared database because later requests change appointment and payment records.

### Endpoint reference

| Method under /api | Purpose |
| --- | --- |
| GET dashboard, me, patients/me | Portal snapshot or current identity |
| PUT patients/me/reminders | Boolean enabled controls advance email reminders for the signed-in patient. Read me.reminder_emails from the dashboard. |
| PUT profile | Update name and phone |
| GET doctors, departments, treatments, schedules | Browse catalog and shifts |
| POST admin/doctors | Create or edit by doctor user ID. Send active explicitly |
| POST admin/departments, admin/treatments | Save a catalog record with optional ID |
| DELETE admin/departments/{id}, admin/treatments/{id} | Remove unreferenced record |
| PUT schedules | Replace own week. Array of weekday, start, end, minutes and breaks |
| GET schedules/slots?doctor=2&date=2026-12-28 | Generate available and blocked times. Replace the sample date |
| GET appointments, history, queue | Authorized visits and progress |
| POST appointments | Send doctor user ID, treatment ID, starts, reason and method ONLINE or HOSPITAL |
| POST appointments/{id}/{action} | CHECKED_IN, IN_CONSULTATION, NO_SHOW or eligible CANCELLED |
| POST consultations/{id} | Finish visit with symptoms, diagnosis, notes, advice, followUp and medicines |
| GET prescriptions | Authorized consultation headers. Medicines included separately in dashboard |
| GET leaves, POST leaves | Browse or request with starts, ends and reason |
| POST admin/leaves/{id} | Send boolean approve and remarks |
| PUT admin/policy | Set annual and consecutive days |
| GET rescheduling/{id} | Admin ranked options |
| POST rescheduling/{id}/{action} | propose, accept, reject or move. Send doctor and starts for stale-proposal checks |
| GET payments, POST payments/{appointmentId} | History or simulation confirmation |
| GET notifications, PUT notifications/{id} | Inbox or mark read. Use zero for all |
| GET analytics, audit | Patient count and operational audit. Charts aggregate the admin dashboard |

Typical failures include 400 validation, 401 missing or expired credentials, 403 authorization or CSRF, 404 missing record, 409 conflict and 429 authentication throttling. Service errors include message. Security middleware can return empty bodies. On a slot conflict refresh availability before retrying. Only clinical staff should type fictional clinical content. PDF rendering happens locally from authorized records.

## Local monitoring

Open Monitoring in the Super Admin portal. The view refreshes every 15 seconds.
GET /api/admin/monitoring returns aggregate metrics. Traffic counts reset on backend restart
and exclude monitoring polls. GET /actuator/health on port 8080 requires Super Admin access.
Under Audit logs, Application logs shows the 200 newest approved events from MySQL.

For Windows process monitoring, run `.\scripts\monitor.ps1` from the project root.
Use `-Once` for a single sample or `-FrontendPort 5173` if Vite uses that port.
The script samples the Windows processes listening on the configured ports every two seconds.
CPU is the share of total machine capacity and memory is the working set in MiB.
A listening port alone does not verify application health. Press Ctrl+C to exit the monitor.
