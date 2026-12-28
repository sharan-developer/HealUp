# Questions judges may ask

**Why use one database?** A booking is one row. Each portal reads its own view of that row. No copying between portals is required.

**What happens when two people click Book?** MySQL makes the second writer wait. It reads the new booking after the first transaction commits. It then returns a conflict. The test starts two Java threads together to check this.

**Why do you need both a lock and a unique index?** An index catches identical starts. A longer appointment can also overlap another start. The service checks both ends of each interval while the lock is held.

**Is smart scheduling an AI prediction?** It is a deterministic filter and ranking algorithm. Specialty, department, hours and conflicts decide eligibility. Time distance determines order. It makes no clinical decisions.

**Why can a proposal fail?** An offer has no reservation. Someone else may book first. Acceptance checks again and the patient keeps an unresolved visit if the slot has gone.

**How are notes protected?** The API checks the signed cookie, role and record owner. The admin projection omits reasons and clinical fields. The browser never receives a password hash.

**Why combine JPA and SQL?** Spring Data simplifies account persistence. SQL makes the exact joins, selected columns and row lock easy to inspect. Both participate in the same database transaction.

**What happens when mail fails?** Portal notifications commit with the visit. SMTP runs after commit in another thread. A failed email cannot erase the booking.

**How do you calculate waiting time?** Count waiting tickets ahead and an active consultation, then multiply by the scheduled visit duration. This is a rough estimate.

**What would you change for a large hospital?** Use consistent resource-level locks, paginated database queries, dedicated reporting projections, tested backups, monitored delivery queues, managed secrets and a formal privacy and clinical safety review.
