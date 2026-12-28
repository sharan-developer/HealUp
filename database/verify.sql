-- Select the active hospital schema in Workbench before running these read-only queries.
SELECT role,active,COUNT(*) AS accounts FROM users GROUP BY role,active;
SELECT status,COUNT(*) AS visits FROM appointments GROUP BY status;
SELECT l.id,u.name,l.starts,l.ends,l.status,COUNT(a.id) AS affected,
 COUNT(DISTINCT a.patient) AS patients
 FROM leave_requests l JOIN users u ON l.doctor=u.id
 LEFT JOIN appointments a ON a.doctor=l.doctor AND DATE(a.starts) BETWEEN l.starts AND l.ends
 AND a.status IN ('BOOKED','RESCHEDULE_REQUIRED')
 GROUP BY l.id,u.name,l.starts,l.ends,l.status;
SELECT method,SUM(amount) AS confirmed_inr FROM payments WHERE paid_at IS NOT NULL GROUP BY method;
SELECT a.ref,h.event,h.starts,h.created_at FROM appointments a JOIN history h ON a.id=h.appointment ORDER BY h.id DESC LIMIT 25;
-- Both conflict queries should return zero rows.
SELECT a.ref,b.ref FROM appointments a JOIN appointments b ON a.id<b.id
 AND a.doctor=b.doctor AND a.occupied IS NOT NULL AND b.occupied IS NOT NULL
 AND a.starts<b.ends AND b.starts<a.ends;
SELECT a.ref,b.ref FROM appointments a JOIN appointments b ON a.id<b.id
 AND a.patient=b.patient AND a.occupied IS NOT NULL AND b.occupied IS NOT NULL
 AND a.starts<b.ends AND b.starts<a.ends;

-- Every visit should have one payment record, including unpaid visits.
SELECT a.ref AS missing_payment
FROM appointments a LEFT JOIN payments p ON p.appointment = a.id
WHERE p.id IS NULL;

-- Active tickets must belong to the scheduled doctor and visit date.
SELECT a.ref AS inconsistent_ticket
FROM appointments a LEFT JOIN queue_entries q ON q.appointment = a.id
WHERE a.status IN ('CHECKED_IN', 'IN_CONSULTATION')
  AND (q.id IS NULL OR q.doctor <> a.doctor OR q.day_of_visit <> DATE(a.starts));

-- Only one open proposal is allowed for an unresolved appointment.
SELECT a.ref, a.status, COUNT(*) AS pending_offers
FROM appointments a JOIN proposals p ON p.appointment = a.id
WHERE p.status = 'PENDING'
GROUP BY a.id, a.ref, a.status
HAVING a.status <> 'RESCHEDULE_REQUIRED' OR COUNT(*) > 1;

-- Delivery totals without exposing email addresses.
SELECT reminder_type, status, COUNT(*) AS jobs, MAX(retry_count) AS max_retries
FROM appointment_reminders
GROUP BY reminder_type, status ORDER BY reminder_type, status;

-- Pending advance notices must still match a booked visit and patient preference.
SELECT r.id AS stale_reminder
FROM appointment_reminders r
JOIN appointments a ON a.id = r.appointment_id
JOIN users u ON u.id = a.patient
WHERE r.status = 'PENDING' AND r.reminder_type LIKE 'BEFORE%'
  AND (a.status <> 'BOOKED' OR a.starts <> r.appointment_time
       OR a.reminder_revision <> r.revision OR NOT u.reminder_emails);

SELECT id AS inconsistent_delivery_time FROM appointment_reminders
WHERE (status = 'SENT') <> (sent_at IS NOT NULL);
