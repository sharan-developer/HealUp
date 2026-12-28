# Five-minute walkthrough

Use three isolated browser profiles so cookies stay separate. Open localhost:5173 in each. The initial password is Vitalis!26 for the dev users. Use the freshly seeded database for this sequence. Refresh inactive tabs manually or wait for query refresh.

## 0:00–0:50 | Patient

Sign in as patient@vitalis.test. Show the upcoming cardiology visit, recent record and receipt. Open Find doctors and filter by department. Choose Dr. Meera Rao, select a treatment and an open slot two days ahead. Enter a fictional reason and simulate an online payment. Show confirmation, the notification and the receipt.

## 0:50–1:50 | Doctor

Sign in as doctor@vitalis.test. Open Today’s visits. Check in the first seeded patient, start the consultation, then use Write prescription. Enter fictional training values in each required field and finish. For the first seeded visit today, sign in separately as patient7@vitalis.test to see the queue before completion and download the prescription afterward. Open Leave management and point out tomorrow’s submitted conference request. A second request on another date can demonstrate preview and balance.

## 1:50–3:15 | Administrator

Use admin@vitalis.test. Open Leave approvals. Select Dr. Arjun Sharma’s pending request for tomorrow. Six seeded visits conflict. Select Aarav Mehta and compare the other specialist with times for the original doctor after leave. Explain that the totals describe the selected visit. Enter remarks and approve. All affected visits enter RESCHEDULE_REQUIRED.

## 3:15–4:20 | Patient consent

In Rescheduling centre choose Aarav and propose Dr. Meera Rao’s closest time. Leave another visit unresolved to show manual control. Return to patient@vitalis.test and refresh My appointments. Accept the proposal. Open details and compare the old and new entries. Show how the unresolved count falls and the appointment moves to doctor2@vitalis.test. A rejected proposal remains available for manual resolution.

## 4:20–5:00 | Evidence

Filter Analytics to the last 30 days, inspect payments and Audit logs. Run database/verify.sql in Workbench. Explain why only one competing booking commits. Show the race test in HospitalTest.java. Finish with the limits of the demonstration, including fictional data, simulated payments and no automated clinical advice.
