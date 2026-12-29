package com.healup.service;

import static com.healup.service.Hospital.n;
import static com.healup.service.Hospital.time;

import com.healup.repository.Store;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AppointmentReminderService {
  private static final org.slf4j.Logger log =
      org.slf4j.LoggerFactory.getLogger(AppointmentReminderService.class);

  public record Change(long appointment, String type) {}

  public record Preference(long patient, boolean enabled) {}

  public record Ready(long id) {}

  private final Store db;
  private final AppointmentEmail mail;
  private final ApplicationEventPublisher events;
  private final TransactionTemplate transaction;
  private final Set<Integer> minutes;
  private final ZoneId zone;
  private final int maxRetries;

  public AppointmentReminderService(
    Store db,
    AppointmentEmail mail,
    ApplicationEventPublisher events,
    PlatformTransactionManager manager,
    Environment env,
    @Value("${reminders.minutes}") List<Integer> offsets,
    @Value("${reminders.demo}") boolean demo,
    @Value("${reminders.max-retries}") int maxRetries,
    @Value("${HOSPITAL_ZONE:Asia/Kolkata}") String zone
  ) {
    this.db = db;
    this.mail = mail;
    this.events = events;
    this.zone = ZoneId.of(zone);
    this.maxRetries = Math.clamp(maxRetries, 0, 10);
    this.minutes = new TreeSet<>(offsets);
    if (
      minutes.stream().anyMatch(m -> m <= 0)
    ) throw new IllegalArgumentException("Use positive reminder minutes");
    if (demo && env.matchesProfiles("dev")) minutes.add(2);
    transaction = new TransactionTemplate(manager);
    transaction.setIsolationLevel(
      TransactionDefinition.ISOLATION_READ_COMMITTED
    );
    transaction.setPropagationBehavior(
      TransactionDefinition.PROPAGATION_REQUIRES_NEW
    );
  }

  private LocalDateTime now() {
    return LocalDateTime.now(zone);
  }

  // The visit and its delivery plan commit together. No network calls occur here.
  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void changed(Change event) {
    long id = event.appointment();
    if (!event.type().equals("CONFIRMATION")) {
      db.run(
        "update appointment_reminders set status='CANCELLED' where appointment_id=? and status='PENDING'",
        id
      );
    }
    if (event.type().equals("STOP")) return;
    if (event.type().equals("RESCHEDULED")) db.run(
      "update appointments set reminder_revision=reminder_revision+1 where id=?",
      id
    );
    var a = db.one(
      "select a.id,a.starts,a.reminder_revision,u.reminder_emails from appointments a join users u on u.id=a.patient where a.id=?",
      id
    );
    var at = now();
    if (!time(a, "starts").isAfter(at)) return;
    long job = enqueue(a, event.type(), at);
    if (
      !event.type().equals("CANCELLATION") &&
      Boolean.TRUE.equals(a.get("reminder_emails"))
    ) plan(a, at);
    events.publishEvent(new Ready(job));
  }

  private long enqueue(Map<String, Object> a, String type, LocalDateTime due) {
    return db.add(
      """
      insert into appointment_reminders(appointment_id,revision,reminder_type,appointment_time,scheduled_at,next_attempt_at)
      values(?,?,?,?,?,?) on duplicate key update id=last_insert_id(id)
      """,
      a.get("id"),
      a.get("reminder_revision"),
      type,
      a.get("starts"),
      due,
      due
    );
  }

  private void plan(Map<String, Object> a, LocalDateTime at) {
    for (int offset : minutes) {
      var due = time(a, "starts").minusMinutes(offset);
      if (due.isBefore(at)) continue;
      long job = enqueue(a, "BEFORE_" + offset, due);
      db.run(
        "update appointment_reminders set status='PENDING' where id=? and status='CANCELLED'",
        job
      );
    }
  }

  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void preference(Preference pref) {
    if (!pref.enabled()) {
      db.run(
        """
        update appointment_reminders r join appointments a on a.id=r.appointment_id
        set r.status='CANCELLED' where a.patient=? and r.status='PENDING' and r.reminder_type like 'BEFORE%'
        """,
        pref.patient()
      );
    } else {
      var at = now();
      for (var a : db.rows(
        "select id,starts,reminder_revision from appointments where patient=? and status='BOOKED' and starts>?",
        pref.patient(),
        at
      ))
        plan(a, at);
    }
  }

  // Also cover pre-migration visits, never replay old confirmations.
  @EventListener(ApplicationReadyEvent.class)
  public void reconcile() {
    transaction.executeWithoutResult(tx -> {
      db.number("select id from policy where id=1 for update");
      var at = now();
      for (var job : db.rows(
        "select id,reminder_type from appointment_reminders where status='PENDING' and reminder_type like 'BEFORE%'"
      )) {
        if (
          !minutes.contains(
            Integer.parseInt(job.get("reminder_type").toString().substring(7))
          )
        ) db.run(
          "update appointment_reminders set status='CANCELLED' where id=? and status='PENDING'",
          job.get("id")
        );
      }
      for (var a : db.rows(
        """
        select a.id,a.starts,a.reminder_revision from appointments a join users u on u.id=a.patient
        where a.status='BOOKED' and a.starts>? and u.reminder_emails
        """,
        at
      ))
        plan(a, at);
    });
  }

  @Async
  @TransactionalEventListener
  public void afterCommit(Ready event) {
    if (mail.configured()) deliver(event.id());
  }

  @Scheduled(cron = "0 * * * * *", zone = "${HOSPITAL_ZONE:Asia/Kolkata}")
  public void tick() {
    var at = now();
    db.run(
      "update appointment_reminders set status='EXPIRED' where status='PENDING' and appointment_time<=?",
      at
    );
    if (!mail.configured()) return;
    for (var row : db.rows(
      "select id from appointment_reminders where status='PENDING' and next_attempt_at<=? order by next_attempt_at,id limit 100",
      at
    ))
      deliver(n(row, "id"));
  }

  // Lock only the delivery row. A second worker skips it or sees the final status.
  void deliver(long id) {
    transaction.executeWithoutResult(tx -> {
      var jobs = db.rows(
        """
        select * from appointment_reminders where id=? and status='PENDING'
        and next_attempt_at<=? for update skip locked
        """,
        id,
        now()
      );
      if (jobs.isEmpty()) return;
      var job = jobs.getFirst();
      var a = db.one(
        """
        select a.starts,a.status,a.reminder_revision,u.name,u.email,u.reminder_emails,u.active
        from appointments a join users u on u.id=a.patient where a.id=?
        """,
        job.get("appointment_id")
      );
      String type = job.get("reminder_type").toString();
      boolean timed = type.startsWith("BEFORE_");
      var starts = time(a, "starts");
      String expected = type.equals("CANCELLATION") ? "CANCELLED" : "BOOKED";
      if (
        !expected.equals(a.get("status")) ||
        !starts.equals(time(job, "appointment_time")) ||
        n(a, "reminder_revision") != n(job, "revision") ||
        !Boolean.TRUE.equals(a.get("active")) ||
        (timed && !Boolean.TRUE.equals(a.get("reminder_emails")))
      ) {
        db.run(
          "update appointment_reminders set status='CANCELLED' where id=?",
          id
        );
        return;
      }
      if (
        !starts.isAfter(now()) ||
        (timed &&
          db.number(
            """
            select count(*) from appointment_reminders where appointment_id=? and revision=?
            and reminder_type like 'BEFORE%' and scheduled_at>? and scheduled_at<=? and status<>'CANCELLED'
            """,
            job.get("appointment_id"),
            job.get("revision"),
            job.get("scheduled_at"),
            now()
          ) > 0)
      ) {
        db.run(
          "update appointment_reminders set status='EXPIRED' where id=?",
          id
        );
        return;
      }
      String recipient = (String) a.get("email");
      if (!Mail.canEmail(recipient)) {
        db.run("update appointment_reminders set status='SKIPPED' where id=?", id);
        return;
      }
      try {
        mail.send(
          type,
          a.get("name").toString(),
          recipient,
          starts.atZone(zone)
        );
        log.info("Appointment email submitted");
      } catch (Exception failure) {
        int retries = (int) n(job, "retry_count");
        var next = now().plusMinutes(1L << Math.min(retries, 5));
        boolean retry = retries < maxRetries && next.isBefore(starts);
        if (retry) log.warn("Appointment email retry scheduled");
        else log.error("Appointment email delivery failed");
        db.run(
          "update appointment_reminders set status=?,retry_count=?,next_attempt_at=? where id=?",
          retry ? "PENDING" : "FAILED",
          retry ? retries + 1 : retries,
          next,
          id
        );
        return;
      }
      db.run(
        "update appointment_reminders set sent_at=?,status='SENT' where id=?",
        now(),
        id
      );
    });
  }
}
