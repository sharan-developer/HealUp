# Architecture

```mermaid
flowchart LR
 Browser[React Router and Query] --> Axios
 Axios --> Proxy[Vite or Nginx]
 Proxy --> Security[Spring Security]
 Security --> REST[Auth and Portal controllers]
 REST --> Identity
 REST --> Hospital
 Identity --> Accounts[Spring Data JPA]
 Hospital --> Store[Spring JDBC projections]
 Accounts --> DB[(MySQL 8)]
 Store --> DB
 Hospital --> Mail[After-commit SMTP]
 Flyway --> DB
```

The browser uses a same-origin proxy. Spring verifies the signed cookie and account revision on each request. Login, signup and state changes require the CSRF cookie and matching request header. Login limits use an in-memory per-address minute window. Restart clears counters. Reverse proxies can group users under one address. Logout increments the account revision and ends all sessions for that user.

The REST layer validates request records. The service enforces roles and ownership. JPA manages identity and JDBC returns projected rows within the same Spring-managed transaction. Dashboard data is a role-specific snapshot refreshed every 12 seconds. This limits request coordination for the small demo. Large deployments should use paged projections, aggregate queries and incremental updates.

Booking, schedule edits, leave decisions and proposal acceptance serialize on SELECT FOR UPDATE of the policy row. READ COMMITTED makes a waiting writer see the latest committed bookings. The simple lock bounds throughput but makes patient and doctor overlap checks deterministic. A unique doctor/start guard provides an additional invariant. On rollback no notification is visible and no email event is sent.

Alternatives consider active clinicians of the same specialty and department, plus the original doctor outside leave. The service generates seven days of options from the original date or today, whichever is later. It excludes breaks, leave, occupied intervals and patient conflicts. It orders by absolute time difference and then clinician ID. Proposals reserve no capacity. Acceptance repeats the checks while holding the lock. A conflict returns HTTP 409 and preserves the unresolved appointment.
