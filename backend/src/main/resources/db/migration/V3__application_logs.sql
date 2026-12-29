CREATE TABLE application_logs (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  logged_at TIMESTAMP(3) NOT NULL,
  level VARCHAR(5) NOT NULL,
  logger VARCHAR(80) NOT NULL,
  message VARCHAR(200) NOT NULL,
  INDEX idx_application_logs_time (logged_at)
);
