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
