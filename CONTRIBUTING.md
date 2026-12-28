# Contributing to HealUp

## Protect demo data

Use fictional patients. Keep .env, runtime credentials, database exports, browser traces and test screenshots outside commits. Use an isolated MySQL instance for write tests and leave SMTP disabled there. Check the selected database before running any migration.

## Make a focused change

Start from the current main branch. Group related source changes and tests into reviewable commits. Use a short subject such as "fix(auth): reject mismatched portal credentials". Do not edit applied Flyway migrations. Add a higher numbered migration and document any new configuration in .env.example.

## Verify before sharing

- Run npm run build in frontend. Run the utility and portal checks described in [the README](README.md#tests).
- For backend changes run mvn test in backend with the dedicated healup_test schema and Java 25.
- For permission changes test both authorized and unauthorized roles. API checks must work even when the frontend is bypassed.
- For schema changes inspect database/verify.sql in a test schema and review indexes and foreign keys.
- Review git status --short, git diff --cached and git diff --cached --check. Include the commands you ran and any skipped checks in your pull request.
