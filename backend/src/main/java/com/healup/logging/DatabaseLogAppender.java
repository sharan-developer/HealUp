package com.healup.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.sql.Timestamp;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DatabaseLogAppender extends UnsynchronizedAppenderBase<ILoggingEvent> {
  // Only these complete messages are safe for the admin view. Never store MDC,
  // exception details, request parameters or arbitrary formatted messages.
  private static final Pattern SAFE = Pattern.compile(
    "Processing (login|logout|registration) request|Processing CSRF token request|" +
    "(Login successful for role|Logout successful for role|User registered successfully with role|" +
    "Acquired policy lock for role):? (PATIENT|DOCTOR|SUPER_ADMIN)|" +
    "Checking treatment and appointment availability|" +
    "(Patient reminder preference update|Profile update|Doctor account (creation|update)|" +
    "Appointment (booking|cancellation|rescheduling)) committed|" +
    "Processing email notification|Email skipped for demo or invalid recipient|" +
    "Email notification skipped due to missing SMTP configuration|" +
    "Portal notification email submitted successfully|Email notification failed. Exception type: [A-Za-z]+Exception|" +
    "Appointment email (submitted|retry scheduled|delivery failed)|" +
    "Request rejected with HTTP [45][0-9]{2}|Database operation failed"
  );

  private final JdbcTemplate jdbc;
  private final Logger source = (Logger) LoggerFactory.getLogger("com.healup");
  private final AtomicBoolean warned = new AtomicBoolean();
  private final ThreadPoolExecutor writer = new ThreadPoolExecutor(
    1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(512),
    task -> new Thread(task, "healup-log-writer")
  );

  public DatabaseLogAppender(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @PostConstruct
  void attach() {
    setContext(source.getLoggerContext());
    setName("HEALUP_DATABASE");
    start();
    source.addAppender(this);
  }

  @Override
  protected void append(ILoggingEvent event) {
    String name = event.getLoggerName();
    String message = event.getFormattedMessage();
    if (message == null || message.length() > 200 || !SAFE.matcher(message).matches()) return;
    String component = name.substring(name.lastIndexOf('.') + 1);
    if (!component.matches("Auth|Hospital|Mail|AppointmentReminderService|Problems|Store")) return;
    Timestamp time = new Timestamp(event.getTimeStamp());
    String level = event.getLevel().toString();
    // Independent connection and bounded queue keep logging off request transactions.
    try {
      writer.execute(() -> {
        try {
          jdbc.update("INSERT INTO application_logs(logged_at,level,logger,message) VALUES(?,?,?,?)",
              time, level, component, message);
          warned.set(false);
        } catch (RuntimeException failure) {
          warnOnce();
        }
      });
    } catch (RejectedExecutionException full) {
      warnOnce();
    }
  }

  private void warnOnce() {
    if (warned.compareAndSet(false, true))
      LoggerFactory.getLogger(DatabaseLogAppender.class)
          .warn("Database logging unavailable. Check console or file logs.");
  }

  @Scheduled(cron = "0 15 2 * * *", zone = "Asia/Kolkata")
  public void expire() {
    try {
      jdbc.update("DELETE FROM application_logs WHERE logged_at < NOW() - INTERVAL 30 DAY");
    } catch (RuntimeException failure) {
      warnOnce();
    }
  }

  @PreDestroy
  void detach() {
    source.detachAppender(this);
    stop();
    writer.shutdown();
    try {
      if (!writer.awaitTermination(5, TimeUnit.SECONDS)) writer.shutdownNow();
    } catch (InterruptedException interrupted) {
      writer.shutdownNow();
      Thread.currentThread().interrupt();
    }
  }
}
