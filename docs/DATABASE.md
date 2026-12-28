# HealUp relational model

```mermaid
erDiagram
    appointments ||--o{ appointment_reminders : appointment_id
    departments ||--o{ treatments : department
    users ||--o| doctors : user_id
    departments ||--o{ doctors : department
    users ||--o{ schedules : doctor
    schedules ||--o{ breaks : schedule_id
    users ||--o{ leave_requests : doctor
    users ||--o{ appointments : doctor
    users ||--o{ appointments : patient
    treatments ||--o{ appointments : treatment
    appointments ||--o{ history : appointment
    users ||--o{ history : actor
    users ||--o{ history : doctor
    appointments ||--o{ proposals : appointment
    users ||--o{ proposals : doctor
    appointments ||--o| consultations : appointment
    consultations ||--o{ medicines : consultation
    appointments ||--o| payments : appointment
    appointments ||--o| queue_entries : appointment
    users ||--o{ queue_entries : doctor
    users ||--o{ notifications : recipient
    users ||--o{ audit_logs : actor
```

Appointment reminders use [V2](../backend/src/main/resources/db/migration/V2__appointment_reminders.sql). See [delivery states and retry rules](EMAIL_REMINDERS.md).

The initial schema lives in [V1](../backend/src/main/resources/db/migration/V1__hospital.sql). Flyway owns schema changes. Add a numbered migration instead of editing an applied version. Inspect [verification queries](../database/verify.sql) in Workbench.

- Users hold identity, patient contact fields and the token revision. Doctors extend users by a unique foreign key. Doctors and treatments share a department. A department offers its entire treatment list. Replacement clinicians must also match the original specialty.
- A schedule has one shift per ISO weekday and any number of disjoint breaks. Intervals include their start and exclude their end. Slots are computed on demand, avoiding duplicated inventory. Appointments retain the original duration when weekly hours change.
- Appointment references are unique. The generated occupied column contains a start only for live bookings. MySQL permits multiple NULLs in a unique index. The service also checks interval overlaps under a database lock. History snapshots retain the doctor and start. Proposals remain separate until accepted.
- Leave uses calendar days, inclusive on both ends. Pending and approved requests reserve balance. Requests stay within a calendar year. The policy row doubles as the scheduling mutex. Resolve checked-in or active consultations before approving leave.
- One consultation per appointment doubles as a prescription header. Medicine rows reference that header. Patient and assigned doctor can read these fields. Admin dashboards omit the clinical fields.
- Payment amounts use DECIMAL(10,2) and Java BigDecimal. A non-null paid_at is a server-confirmed simulation. Reassignment preserves the quoted fee. Cancellation leaves existing receipts intact. Refunds are outside the simulation.
- Queue numbers are unique per doctor and hospital date. Notifications and history commit atomically with changes. Audit entries contain operational identifiers. Times are local hospital wall times. Keep the configured zone stable across restarts.

The dev bootstrap runs only on an empty user table. To repeat a fresh demonstration use a new empty schema or separate Compose project and volume. Keep existing volumes intact. Dates are relative to first startup. The test schema must be named healup_test.
