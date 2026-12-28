# Appointment reminder email

## Gmail setup

Use a dedicated demonstration mailbox and fictional patient details. Use only inboxes you control for delivery tests. The seeded .test addresses cannot receive internet mail. Existing generic portal alerts also use the configured SMTP account. Enabling SMTP can release pending email for existing upcoming visits, so use an isolated demo database for an inbox demonstration.

1. Turn on [Google 2-Step Verification](https://support.google.com/accounts/answer/185833?hl=en) and create a dedicated [app password](https://myaccount.google.com/apppasswords) if your account permits it. Workspace administrators can restrict this option. Never enter your regular password.
2. Update these entries in the private healup/.env. Preserve its existing database settings, Compose project name and secrets. Replace the examples with your own values. Keep the 16-character app password together, without the grouping spaces.
3. Run the command below from the healup directory. Compose reads .env when recreating the service. A Java process launched manually needs the same variables in its environment.

```dotenv
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USER=your-demo-mailbox@gmail.com
SMTP_PASSWORD=your-app-password
HOSPITAL_ADDRESS=Your hospital street address, city and postal code
PORTAL_URL=http://localhost:5173
REMINDER_MINUTES=1440,60,15
REMINDER_MAX_RETRIES=3
REMINDER_DEMO=true
```

```powershell
docker compose up -d --no-deps --force-recreate backend
```

Gmail uses authenticated STARTTLS. Use an HTTPS portal origin accessible to recipients for a hosted deployment. Localhost only works on the machine serving the portal. If no address is configured the template directs patients to contact reception. The button links to /patient/appointments and requires the patient's normal session. It does not embed a token or patient identifier.

## Live demonstration

- Keep the dev profile active. REMINDER_DEMO=true adds a two-minute reminder only under dev. Switch it back to false and recreate the backend after presenting. The regular schedule is a comma-separated list of positive minute offsets.
- Register a patient with an inbox you control. Check Profile settings → Notification preferences. Timed reminders are enabled by default. Turning them off cancels pending advance emails. Turning them back on restores future times. Confirmation, cancellation and rescheduling messages remain active.
- Choose an available time three to five minutes ahead. If necessary configure a dedicated demo doctor's shift to start at that time in My schedule. Select Pay at hospital to keep the demonstration separate from payment notifications.
- Book the visit. Check the confirmation and wait for the two-minute reminder. The scheduler checks on the minute and delivery can take additional time. Booking less than two minutes before the visit skips that reminder.
- Move a second future appointment. Check that its earlier revision has no pending timers. Cancel it and check that the cancellation notice is sent. View the SQL below in Workbench with the active schema selected.

```sql
SELECT appointment_id, revision, reminder_type, appointment_time, scheduled_at,
       next_attempt_at, sent_at, status, retry_count
FROM appointment_reminders
ORDER BY id DESC LIMIT 40;
```

## Delivery semantics

Demo addresses ending in `.test` receive in-app notifications only. Due appointment emails for those addresses are marked SKIPPED without an SMTP attempt or retry.

Flyway V2 adds a preference to users, a revision to appointments and a durable delivery table. New rows commit with the visit. A listener tries immediate notices asynchronously after commit. The minute job processes due rows and expires old visits. Startup reconciles future offsets for existing appointments without replaying their historical confirmations. The hospital clock defaults to Asia/Kolkata and the email always shows IST.

Each visit revision has a unique entry per reminder type. A worker locks one delivery row with FOR UPDATE SKIP LOCKED, checks current status, time, revision and patient preference, then records the result. Rescheduling creates a new revision. Cancellation, leave disruption, check-in and completion retire the old pending rows. SMTP cannot provide exactly-once delivery if a server accepts a message and the connection or database transaction subsequently fails.

Missing SMTP settings leave eligible rows pending. A configured server failure schedules a retry after one minute, then two, then four by default. The retry limit is bounded from zero through ten. An exhausted delivery becomes FAILED. Superseded reminders and expired visits are skipped. SENT means SMTP accepted the message, not proof of inbox delivery. The patient greeting and appointment time are included. The mail query excludes reasons, diagnoses, medicines and consultation notes.

Run the MySQL-backed JUnit suite and the isolated workflow test as described in the README. The UI test toggles the patient preference, reloads and verifies persistence.
