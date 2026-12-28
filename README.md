# HealUp · Care, Connected.
sriba--

A fictional hospital demonstration connecting patients, clinicians and operations staff. A single appointment record brings scheduling, leave conflicts, consultation records, queue progress and simulated INR payments together. The distinguishing workflow is patient-approved replacement scheduling after a clinician takes leave.

**Use fictional data only.** This is a hackathon system. It does not provide clinical recommendations or process money. No regulatory compliance is claimed.

## Project team

[Sharan (@sharan-developer)](https://github.com/sharan-developer) and [Sreevani (@srivaniremidala-sys)](https://github.com/srivaniremidala-sys)

## Start with Docker Desktop

Use Linux containers and Compose v2. In PowerShell open the healup directory.

```powershell
if (!(Test-Path .env)) { powershell.exe -ExecutionPolicy Bypass -File .\setup.ps1 }
docker compose up --build
```

The setup script generates random development secrets once. Keep .env private and retain it for the lifetime of the named volume. The sample config contains blank credentials. If editing manually, fill DB_PASSWORD, MYSQL_ROOT_PASSWORD and a random JWT_SECRET of at least 32 characters. Compose binds only loopback ports. The first image build and database initialization take time. Wait for Spring to start and the seed transaction to finish. Use docker compose ps and docker compose logs backend to check readiness.

- [Web app](http://localhost:5173) through Nginx or Vite
- [Spring API](http://localhost:8080/api/auth/csrf)
- [Swagger UI](http://localhost:8080/swagger-ui/index.html) and [OpenAPI JSON](http://localhost:8080/v3/api-docs)
- [Postman collection](docs/HealUp.postman_collection.json)

Use docker compose stop to pause and docker compose start to resume. The hospital volume retains data. Leave any pre-existing server on 3306 alone. If 3307 is occupied, edit MYSQL_PORT in .env before launching Compose.

## Sign in

Select [Patient](http://localhost:5173/patient/login), [Doctor](http://localhost:5173/doctor/login) or [Admin](http://localhost:5173/admin/login). Each form checks that the account belongs to the selected portal. Sign out before switching accounts in the same browser profile.

All dev accounts use **Vitalis!26**. Account role selects the portal. Open separate browser profiles to keep sessions independent.

| Portal | Development email | Try first |
| --- | --- | --- |
| Patient | patient@vitalis.test | Find doctors, book, pay or accept a new time |
| Doctor | doctor@vitalis.test | Check in a patient and finish a consultation |
| Super Admin | admin@vitalis.test | Review tomorrow’s pending leave and propose alternatives |

Only patients may register publicly. An administrator creates doctors and supplies an initial password. A new doctor must configure hours in My schedule. The development profile seeds one administrator, 12 doctors, 30 patients, six departments, 15 treatments and 84 visits relative to first startup. Subsequent starts preserve all changes. Use a fresh empty development schema for a new calendar scenario. Read the [five-minute walkthrough](docs/HACKATHON_DEMO.md).

## Existing installations

Keep the original private .env with its passwords and JWT key. The upgraded local installation also sets COMPOSE_PROJECT_NAME=vitalis, DB_NAME=vitalis_db and DB_USER=vitalis to reuse the original network, volume and accounts. Retain those settings even though the project directory is now healup. Fresh installations use the new defaults. Demo login identifiers and passwords remain unchanged. Existing appointment references, audit entries and migration history remain valid.

## Branding

Change frontend/src/config/appConfig.ts and rebuild the frontend. The logo file should include the full wordmark on a transparent background. The emblem crop uses x as a fraction of image width, y and size as fractions of image height. The favicon, compact logo, authentication screens, portal navigation and PDF headers share that asset. For API documentation and mail, edit the brand properties in backend/src/main/resources/application.properties. Rebuild with docker compose up -d --build --no-deps backend frontend.

## MySQL Workbench

Create a Standard TCP/IP connection with host 127.0.0.1, port 3307 (or MYSQL_PORT), username from DB_USER (default healup) and the DB_PASSWORD value from the private .env. Select DB_NAME from .env (default healup_db). Open [database/verify.sql](database/verify.sql) to check counts, conflicts, history and receipts. Flyway applies schema changes automatically. Do not replay migrations by hand.

## Windows and VS Code without Docker

Install JDK 21, Maven 3.9+, Node 22.12+ with npm and MySQL 8. Open this directory in VS Code with Extension Pack for Java. Select JDK 21. Stop this project's containers first if using the same ports. Use a dedicated MySQL instance and choose an unused port. Create only fresh schemas and a new account, using a private password in place of the example token. Check SHOW DATABASES first. Do not point development at an existing hospital database.

```sql
CREATE DATABASE healup_db;
CREATE DATABASE healup_test;
CREATE USER 'healup_dev'@'localhost' IDENTIFIED BY 'REPLACE_WITH_RANDOM_PASSWORD';
GRANT ALL ON healup_db.* TO 'healup_dev'@'localhost';
GRANT ALL ON healup_test.* TO 'healup_dev'@'localhost';
```

Terminal one, from the project directory, using your chosen port.

```powershell
$env:DB_USER='healup_dev'
$env:DB_PASSWORD=[System.Net.NetworkCredential]::new('',(Read-Host 'Database password' -AsSecureString)).Password
$env:TEST_PORT='3307'
$env:DB_URL="jdbc:mysql://localhost:$($env:TEST_PORT)/healup_db?allowPublicKeyRetrieval=true&useSSL=false"
$env:JWT_SECRET=[guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')
$env:SPRING_PROFILES_ACTIVE='dev'
Set-Location backend
mvn test
mvn spring-boot:run
```

Terminal two, from the project directory.

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run build
npm.cmd run dev
```

Maven reads process environment variables. Compose reads .env. The dev profile disables secure-only cookies for localhost HTTP. Outside dev, use a separate empty database, set ADMIN_EMAIL and ADMIN_PASSWORD on first startup, set COOKIE_SECURE=true, terminate HTTPS and replace local JDBC settings with encrypted connections. Use a private strong JWT_SECRET. SMTP_HOST, SMTP_PORT, SMTP_USER and SMTP_PASSWORD are optional. The default HOSPITAL_ZONE is Asia/Kolkata. SMTP messages omit clinical details.

## Appointment email reminders

See [Gmail setup, two-minute demo and delivery verification](docs/EMAIL_REMINDERS.md). Patients manage timed emails under Profile settings. Flyway V2 is additive and the scheduler runs every minute. Keep SMTP settings blank until you intend to send email.

## Tests

HospitalTest uses a real MySQL schema named healup_test on localhost. It inserts unique test records. Provision it separately with the same account as above. Run mvn test in backend with the database variables set. The concurrency case synchronizes two threads and asserts one successful booking and one 409. The suite also covers authentication, role checks, payments, invalid hours, leave limits, competing replacement proposals and prescriptions.

### Frontend checks

Run these from frontend after npm ci. The type check and utility tests work without a server or browser installation.

~~~powershell
npm.cmd run typecheck
npm.cmd test -- utils.spec.ts
~~~

For the portal checks start the development app, then run the following. Set FRONTEND to override the default http://localhost:5173. When Chromium is already installed at a custom location, set BROWSER_EXE to its executable path.

```powershell
npx.cmd playwright install chromium
npm.cmd run test:portals
```

The portal suite visits all pages at desktop, laptop, tablet and mobile widths. For the write workflow, launch another dev backend with SERVER_PORT=8081 and DB_URL pointing to a separate freshly seeded local test schema. Keep the frontend on 5173. The workflow uses real API calls and browser interactions. It consumes one of the six seeded visits for today. Run against fictional test data only.

```powershell
$env:QA_API='http://localhost:8081'
npm.cmd run test:workflow
```

See [Contributing](CONTRIBUTING.md) for migration and pre-commit checks.

## Source map

| Location | Contents |
| --- | --- |
| frontend/src | React, TypeScript, Router, Axios, TanStack Query, Tailwind, Framer Motion, Lucide, Recharts, React Hook Form, Zod, jsPDF |
| frontend/src/config/appConfig.ts | Hospital name, logo, contact, tagline, photography and motion |
| frontend/src/config/theme.ts and styles/theme.css | Palette, typography, responsive rules and dark mode |
| frontend/public | Local photography. See [sources](docs/photos.md) and [Unsplash license](https://unsplash.com/license). Portraits illustrate fictional profiles |
| backend/src/main/java/com/healup | Spring Boot Web, Security, JWT, Bean Validation, Mail, JPA, Hibernate and transactional JDBC |
| backend/src/main/resources/db/migration | Flyway schema |
| backend/src/test | JUnit and Mockito integration tests |
| database and docs | Verification SQL, architecture, API reference and presentation notes |

## Architecture

```mermaid
flowchart LR
 React --> Axios --> Proxy[Vite or Nginx] --> Spring[Security and REST]
 Spring --> Services --> Repositories --> MySQL[(MySQL 8)]
 Services --> Notifications
```

```mermaid
erDiagram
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

See [architecture](docs/ARCHITECTURE.md), [database notes](docs/DATABASE.md), [API reference](docs/API.md) and [interview questions](docs/INTERVIEW_QUESTIONS.md).

## Demo boundaries

- A single scheduling lock, in-memory list pagination, full dashboard snapshots and per-process login throttling suit the small seeded dataset. The proxy can group several clients into the same rate limit.
- Queue estimates use visit duration. Weekly shifts support multiple breaks in one daily window. Leave is measured in whole calendar days within one year. Suggestions look seven days ahead. Fees stay fixed after reassignment.
- Demo records age after initial seeding. No real payments, refund processing, medical decision support, password recovery or external electronic health record integration is provided. PDF fonts target Latin text. SMTP delivery requires a configured server.
- Use a dedicated development environment. Sensitive information must stay out of test fixtures and screenshots. Production use would require independent security, clinical safety, resilience and privacy review.
