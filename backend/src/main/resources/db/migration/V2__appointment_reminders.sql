ALTER TABLE users ADD COLUMN reminder_emails BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE appointments ADD COLUMN reminder_revision INT NOT NULL DEFAULT 0;

CREATE TABLE appointment_reminders (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  appointment_id BIGINT NOT NULL,
  revision INT NOT NULL,
  reminder_type VARCHAR(40) NOT NULL,
  appointment_time DATETIME NOT NULL,
  scheduled_at DATETIME(6) NOT NULL,
  next_attempt_at DATETIME(6) NOT NULL,
  sent_at DATETIME(6),
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  retry_count INT NOT NULL DEFAULT 0,
  CONSTRAINT fk_reminder_visit FOREIGN KEY (appointment_id) REFERENCES appointments(id),
  CONSTRAINT unique_visit_notice UNIQUE (appointment_id, revision, reminder_type),
  INDEX due_reminders (status, next_attempt_at),
  INDEX expired_reminders (status, appointment_time)
);
