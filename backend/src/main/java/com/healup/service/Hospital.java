package com.healup.service;

import static com.healup.exception.Problems.*;

import com.healup.dto.Forms.*;
import com.healup.entity.Account;
import com.healup.repository.Store;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class Hospital {

  private static final Logger logger = LoggerFactory.getLogger(Hospital.class);

  // Only pass fixed operation labels here. Audit text may contain personal data.
  private static void logAfterCommit(String operation) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      logger.debug("No transaction synchronization for {}", operation);
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(
      new TransactionSynchronization() {
        @Override
        public void afterCommit() {
          logger.info("{} committed", operation);
        }
      }
    );
  }

  final Store db;
  final Identity identity;
  final org.springframework.context.ApplicationEventPublisher events;

  public Hospital(
    Store db,
    Identity identity,
    org.springframework.context.ApplicationEventPublisher events
  ) {
    this.db = db;
    this.identity = identity;
    this.events = events;
  }

  @org.springframework.beans.factory.annotation.Value(
    "${HOSPITAL_ZONE:Asia/Kolkata}"
  )
  String zone;

  LocalDateTime now() {
    return LocalDateTime.now(ZoneId.of(zone));
  }

  LocalDate today() {
    return now().toLocalDate();
  }

  static long n(Map<String, Object> row, String key) {
    return ((Number) row.get(key)).longValue();
  }

  static LocalDateTime time(Map<String, Object> row, String key) {
    return LocalDateTime.parse(row.get(key).toString().replace(' ', 'T'));
  }

  static LocalTime clock(Map<String, Object> row, String key) {
    return LocalTime.parse(row.get(key).toString());
  }

  void lock(Account u, String role, String event) {
    allow(role.contains(u.role));
    db.number("select id from policy where id=1 for update");
    logger.trace("Acquired policy lock for role {}", u.role);
    db.run("insert into audit_logs(actor,event) values(?,?)", u.id, event);
  }

  void tell(long id, String msg, String page) {
    inApp(id,msg,page);
    events.publishEvent(new Mail.Alert(id));
  }

  private void inApp(long id, String msg, String page) {
    db.run(
      "insert into notifications(recipient,message,page) values(?,?,?)",
      id,
      msg,
      page
    );
  }

  private void notice(long id, String kind) {
    events.publishEvent(new AppointmentReminderService.Change(id,kind));
  }

  public void reminderPreference(Account u, boolean enabled) {
    lock(u, "PATIENT", "Appointment reminder preference");
    db.run("update users set reminder_emails=? where id=?", enabled, u.id);
    events.publishEvent(new AppointmentReminderService.Preference(u.id, enabled));
    logAfterCommit("Patient reminder preference update");
  }

  public void profile(Account u, Profile f) {
    lock(u, u.role, "Profile update");
    db.run(
      "update users set name=?,phone=? where id=?",
      f.name(),
      f.phone(),
      u.id
    );
    logAfterCommit("Profile update");
  }

  public void doctor(Account u, Doctor f) {
    lock(u, "SUPER_ADMIN", "Doctor update " + f.email());
    if (f.id() == null) {
      long id = identity
        .create(f.name(), f.email(), f.password(), "DOCTOR", null, null)
        .id;
      db.run(
        "insert into doctors(user_id,department,specialty,qualification,experience,fee) values(?,?,?,?,?,?)",
        id,
        f.department(),
        f.specialty(),
        f.qualification(),
        f.experience(),
        f.fee()
      );
      db.run("update users set active=? where id=?", f.active(), id);
      logAfterCommit("Doctor account creation");
    } else {
      var old = db.one("select * from doctors where user_id=?", f.id());
      if (
        n(old, "department") != f.department() ||
        !old.get("specialty").equals(f.specialty()) ||
        !f.active()
      ) require(
        db.number(
          "select count(*) from appointments where doctor=? and occupied is not null",
          f.id()
        ) == 0,
        "Resolve active appointments before reassignment or deactivation"
      );
      db.run(
        "update doctors set department=?,specialty=?,qualification=?,experience=?,fee=? where user_id=?",
        f.department(),
        f.specialty(),
        f.qualification(),
        f.experience(),
        f.fee(),
        f.id()
      );
      db.run(
        "update users set name=?,email=?,active=?,revision=revision+1 where id=? and role='DOCTOR'",
        f.name(),
        f.email(),
        f.active(),
        f.id()
      );
      logAfterCommit("Doctor account update");
    }
  }

  static String table(String kind) {
    allow(List.of("departments", "treatments").contains(kind));
    return kind;
  }

  public void remove(Account u, String kind, long id) {
    lock(u, "SUPER_ADMIN", "Remove " + kind + " " + id);
    db.run("delete from " + table(kind) + " where id=?", id);
  }

  public void catalog(Account u, String kind, Catalog f) {
    lock(u, "SUPER_ADMIN", "Save " + kind + " " + f.name());
    if (table(kind).equals("departments")) {
      if (f.id() == null) db.run(
        "insert into departments(name) values(?)",
        f.name()
      );
      else db.run("update departments set name=? where id=?", f.name(), f.id());
    } else {
      require(
        f.description() != null && !f.description().isBlank(),
        "Enter a description"
      );
      if (f.id() == null) db.run(
        "insert into treatments(name,department,description) values(?,?,?)",
        f.name(),
        f.department(),
        f.description()
      );
      else {
        require(
          db.number(
            "select count(*) from appointments a join treatments t on t.id=a.treatment where t.id=? and t.department<>?",
            f.id(),
            f.department()
          ) == 0,
          "Treatment already in use"
        );
        db.run(
          "update treatments set name=?,department=?,description=? where id=?",
          f.name(),
          f.department(),
          f.description(),
          f.id()
        );
      }
    }
  }

  public void schedule(Account u, List<Shift> shifts) {
    lock(u, "DOCTOR", "Working hours changed");
    db.run(
      "delete b from breaks b join schedules s on s.id=b.schedule_id where doctor=?",
      u.id
    );
    db.run("delete from schedules where doctor=?", u.id);
    for (var s : shifts) {
      require(
        ChronoUnit.MINUTES.between(s.start(), s.end()) >= s.minutes(),
        "Invalid working hours"
      );
      long id = db.add(
        "insert into schedules(doctor,weekday,start_time,end_time,minutes) values(?,?,?,?,?)",
        u.id,
        s.weekday(),
        s.start(),
        s.end(),
        s.minutes()
      );
      var last = s.start();
      for (var b : s
        .breaks()
        .stream()
        .sorted(Comparator.comparing(Block::start))
        .toList()) {
        require(
          !last.isAfter(b.start()) &&
            b.start().isBefore(b.end()) &&
            !b.end().isAfter(s.end()),
          "Blocks must be separate and within the shift"
        );
        db.run(
          "insert into breaks(schedule_id,start_time,end_time) values(?,?,?)",
          id,
          b.start(),
          b.end()
        );
        last = b.end();
      }
    }
  }

  public record Slot(
    long doctor,
    LocalDateTime starts,
    LocalDateTime ends,
    String status
  ) {}

  public List<Slot> slots(
    long doctor,
    LocalDate date,
    long patient,
    long skip
  ) {
    var list = new ArrayList<Slot>();
    var shifts = db.rows(
      "select s.* from schedules s join users u on u.id=s.doctor where active and doctor=? and weekday=?",
      doctor,
      date.getDayOfWeek().getValue()
    );
    if (shifts.isEmpty()) return list;
    var shift = shifts.getFirst();
    var blocks = db.rows(
      "select * from breaks where schedule_id=?",
      shift.get("id")
    );
    boolean leave =
      db.number(
        "select count(*) from leave_requests where doctor=? and status='APPROVED' and ? between starts and ends",
        doctor,
        date
      ) > 0;
    var busy = db.rows(
      "select starts,ends from appointments where id<>? and (doctor=? or patient=?) and starts>=? and starts<? and (occupied is not null or status='COMPLETED')",
      skip,
      doctor,
      patient,
      date,
      date.plusDays(1)
    );
    var end = date.atTime(clock(shift, "end_time"));
    long duration = n(shift, "minutes");
    for (
      var t = date.atTime(clock(shift, "start_time"));
      !t.plusMinutes(duration).isAfter(end);
      t = t.plusMinutes(duration)
    ) {
      var until = t.plusMinutes(duration);
      String status = leave
        ? "On leave"
        : !t.isAfter(now())
          ? "Unavailable"
          : "Available";
      for (var b : blocks)
        if (
          t.toLocalTime().isBefore(clock(b, "end_time")) &&
          until.toLocalTime().isAfter(clock(b, "start_time"))
        ) status = "Unavailable";
      for (var a : busy)
        if (
          t.isBefore(time(a, "ends")) && until.isAfter(time(a, "starts"))
        ) status = "Booked";
      list.add(new Slot(doctor, t, until, status));
    }
    return list;
  }

  Slot check(
    long doctor,
    long patient,
    long treatment,
    LocalDateTime starts,
    long skip
  ) {
    require(
      db.number(
        "select count(*) from doctors d join treatments t on t.department=d.department where user_id=? and t.id=?",
        doctor,
        treatment
      ) > 0,
      "Doctor does not offer this treatment"
    );
    return slots(doctor, starts.toLocalDate(), patient, skip)
      .stream()
      .filter(s -> s.starts.equals(starts) && s.status.equals("Available"))
      .findFirst()
      .orElseThrow(() ->
        new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Time unavailable or already booked. Please select another slot."
        )
      );
  }

  void history(long id, long actor, String event) {
    db.run(
      "insert into history(appointment,actor,event,doctor,starts) select id,?,?,doctor,starts from appointments where id=?",
      actor,
      event,
      id
    );
  }

  public long book(Account u, Booking f) {
    lock(u, "PATIENT", "Appointment booking");
    logger.debug("Checking treatment and appointment availability");
    var slot = check(f.doctor(), u.id, f.treatment(), f.starts(), 0);
    String ref =
      "V-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    long id = db.add(
      "insert into appointments(doctor,patient,treatment,starts,ends,reason,status,ref) values(?,?,?,?,?,?,'BOOKED',?)",
      f.doctor(),
      u.id,
      f.treatment(),
      f.starts(),
      slot.ends,
      f.reason(),
      ref
    );
    db.run(
      "insert into payments(appointment,amount,method,paid_at) select ?,fee,?,? from doctors where user_id=?",
      id,
      f.method(),
      f.method().equals("ONLINE") ? now() : null,
      f.doctor()
    );
    history(id, u.id, "Booked");
    notice(id, "CONFIRMATION");
    inApp(u.id, "Booking confirmed · " + ref, "appointments");
    tell(f.doctor(), "New appointment · " + ref, "history");
    if (f.method().equals("ONLINE")) tell(
      u.id,
      "Simulated payment confirmed · " + ref,
      "payments"
    );
    logAfterCommit("Appointment booking");
    return id;
  }

  Map<String, Object> visit(long id) {
    return db.one("select * from appointments where id=?", id);
  }

  public void transition(Account u, long id, String action) {
    lock(u, "PATIENT DOCTOR", action + " " + id);
    var a = visit(id);
    String old = a.get("status").toString();
    long doctor = n(a, "doctor"),
      patient = n(a, "patient");
    LocalDateTime starts = time(a, "starts");
    if (action.equals("CANCELLED")) {
      allow(u.id == patient);
      require(
        old.equals("RESCHEDULE_REQUIRED") ||
          (old.equals("BOOKED") && starts.isAfter(now())),
        "Cannot cancel this appointment"
      );
      db.run(
        "update proposals set status='WITHDRAWN' where appointment=? and status='PENDING'",
        id
      );
      tell(doctor, "Visit cancelled · " + a.get("ref"), "history");
    } else {
      allow(u.id == doctor);
      require(
        switch (action) {
          case "CHECKED_IN" -> old.equals("BOOKED") &&
            starts.toLocalDate().equals(today());
          case "IN_CONSULTATION" -> old.equals("CHECKED_IN") &&
            db.number(
              "select count(*) from appointments where doctor=? and status='IN_CONSULTATION'",
              doctor
            ) == 0;
          case "NO_SHOW" -> old.equals("BOOKED") && starts.isBefore(now());
          default -> false;
        },
        "Invalid transition or consultation already running"
      );
      if (action.equals("CHECKED_IN")) {
        long ticket = db.number(
          "select coalesce(max(ticket),0)+1 from queue_entries where doctor=? and day_of_visit=?",
          doctor,
          today()
        );
        db.run(
          "insert into queue_entries(appointment,doctor,day_of_visit,ticket) values(?,?,?,?)",
          id,
          doctor,
          today(),
          ticket
        );
      }
    }
    db.run("update appointments set status=? where id=?", action, id);
    history(id, u.id, action);
    notice(id, action.equals("CANCELLED") ? "CANCELLATION" : "STOP");
    if ("CANCELLED".equals(action)) logAfterCommit("Appointment cancellation");
    if (!action.equals("CANCELLED")) events.publishEvent(new Mail.Alert(patient));
    inApp(
      patient,
      a.get("ref") + " · " + action.replace('_', ' '),
      "appointments"
    );
  }

  public void finish(Account u, long id, Notes f) {
    lock(u, "DOCTOR", "Consultation completed " + id);
    var a = visit(id);
    allow(u.id == n(a, "doctor"));
    require(
      a.get("status").equals("IN_CONSULTATION"),
      "Start the consultation first"
    );
    require(
      f.followUp() == null || !f.followUp().isBefore(today()),
      "Invalid follow-up date"
    );
    long c = db.add(
      "insert into consultations(appointment,symptoms,diagnosis,notes,advice,follow_up) values(?,?,?,?,?,?)",
      id,
      f.symptoms(),
      f.diagnosis(),
      f.notes(),
      f.advice(),
      f.followUp()
    );
    for (var m : f.medicines())
      db.run(
        "insert into medicines(consultation,name,dosage,frequency,duration,instructions) values(?,?,?,?,?,?)",
        c,
        m.name(),
        m.dosage(),
        m.frequency(),
        m.duration(),
        m.instructions()
      );
    db.run("update appointments set status='COMPLETED' where id=?", id);
    history(id, u.id, "Completed");
    notice(id, "STOP");
    tell(
      n(a, "patient"),
      "Consultation record available · " + a.get("ref"),
      f.medicines().isEmpty() ? "records" : "prescriptions"
    );
  }

  public void pay(Account u, long id) {
    lock(u, "PATIENT SUPER_ADMIN", "Payment confirmed " + id);
    var a = visit(id);
    allow(u.role.equals("SUPER_ADMIN") || u.id == n(a, "patient"));
    require(
      !List.of("CANCELLED", "NO_SHOW").contains(a.get("status")) &&
        db.run(
          "update payments set paid_at=?,method=? where appointment=? and paid_at is null",
          now(),
          u.role.equals("PATIENT") ? "ONLINE" : "HOSPITAL",
          id
        ) == 1,
      "Payment unavailable or already confirmed"
    );
    tell(
      n(a, "patient"),
      "Demo payment confirmed · " + a.get("ref"),
      "payments"
    );
  }

  public void policy(Account u, Policy p) {
    lock(u, "SUPER_ADMIN", "Leave policy updated");
    require(p.annual() >= p.consecutive(), "Check annual allowance");
    db.run(
      "update policy set annual=?,consecutive=? where id=1",
      p.annual(),
      p.consecutive()
    );
  }

  void validateLeave(long doctor, LocalDate start, LocalDate end, long skip) {
    require(
      !start.isBefore(today()) &&
        !end.isBefore(start) &&
        start.getYear() == end.getYear(),
      "Choose a current or future period in one calendar year"
    );
    var policy = db.one("select * from policy where id=1");
    long used = 0;
    var days = new TreeSet<LocalDate>();
    for (var l : db.rows(
      "select starts,ends from leave_requests where doctor=? and id<>? and year(starts)=? and status<>'REJECTED'",
      doctor,
      skip,
      start.getYear()
    )) {
      LocalDate a = LocalDate.parse(l.get("starts").toString()),
        b = LocalDate.parse(l.get("ends").toString());
      require(end.isBefore(a) || start.isAfter(b), "Overlapping leave request");
      used += ChronoUnit.DAYS.between(a, b) + 1;
      a.datesUntil(b.plusDays(1)).forEach(days::add);
    }
    require(
      used + ChronoUnit.DAYS.between(start, end) + 1 <= n(policy, "annual"),
      "Insufficient leave balance"
    );
    long count = ChronoUnit.DAYS.between(start, end) + 1;
    for (
      var d = start.minusDays(1);
      days.contains(d);
      d = d.minusDays(1)
    ) count++;
    for (var d = end.plusDays(1); days.contains(d); d = d.plusDays(1)) count++;
    require(
      count <= n(policy, "consecutive"),
      "Consecutive day limit exceeded"
    );
  }

  public void apply(Account u, Leave f) {
    lock(u, "DOCTOR", "Leave application");
    validateLeave(u.id, f.starts(), f.ends(), 0);
    db.run(
      "insert into leave_requests(doctor,starts,ends,reason,status) values(?,?,?,?,'PENDING')",
      u.id,
      f.starts(),
      f.ends(),
      f.reason()
    );
    tell(u.id, "Leave submitted", "leave");
    for (var admin : db.rows("select id from users where role='SUPER_ADMIN'"))
      tell(n(admin, "id"), "New leave request · " + u.name, "leave");
  }

  public void decide(Account u, long id, Decision f) {
    lock(u, "SUPER_ADMIN", "Leave decision " + id);
    var l = db.one("select * from leave_requests where id=?", id);
    require(l.get("status").equals("PENDING"), "Already reviewed");
    long doctor = n(l, "doctor");
    String status = f.approve() ? "APPROVED" : "REJECTED";
    if (f.approve()) {
      var start = LocalDate.parse(l.get("starts").toString());
      var end = LocalDate.parse(l.get("ends").toString());
      validateLeave(doctor, start, end, id);
      for (var a : db.rows(
        "select * from appointments where doctor=? and occupied is not null and date(starts) between ? and ?",
        doctor,
        start,
        end
      )) {
        require(a.get("status").equals("BOOKED"), "Finish active visits first");
        db.run(
          "update appointments set status='RESCHEDULE_REQUIRED' where id=?",
          a.get("id")
        );
        history(n(a, "id"), u.id, "Leave approved");
        notice(n(a, "id"), "STOP");
        tell(
          n(a, "patient"),
          "New time needed · " + a.get("ref"),
          "appointments"
        );
      }
    }
    db.run(
      "update leave_requests set status=?,remarks=? where id=?",
      status,
      f.remarks(),
      id
    );
    tell(doctor, "Leave " + status, "leave");
  }

  public List<Slot> alternatives(Account u, long id) {
    allow(u.role.equals("SUPER_ADMIN"));
    var a = visit(id);
    var original = time(a, "starts");
    var list = new ArrayList<Slot>();
    var doctors = db.rows(
      "select d.user_id from doctors d join doctors o on d.department=o.department and d.specialty=o.specialty join users u on u.id=d.user_id where o.user_id=? and u.active",
      a.get("doctor")
    );
    for (var d : doctors)
      for (int offset = 0; offset < 7; offset++) {
        long doctor = n(d, "user_id");
        var day = (
          original.toLocalDate().isBefore(today())
            ? today()
            : original.toLocalDate()
        ).plusDays(offset);
        if (
          doctor == n(a, "doctor") &&
          db.number(
            "select count(*) from leave_requests where doctor=? and status='PENDING' and ? between starts and ends",
            doctor,
            day
          ) > 0
        ) continue;
        for (var s : slots(doctor, day, n(a, "patient"), id))
          if (
            s.status.equals("Available") &&
            (!s.starts.equals(original) || doctor != n(a, "doctor"))
          ) list.add(s);
      }
    list.sort(
      Comparator.comparingLong((Slot s) ->
        Math.abs(ChronoUnit.MINUTES.between(original, s.starts))
      ).thenComparingLong(Slot::doctor)
    );
    return list;
  }

  public void move(Account u, long id, Move move, String action) {
    lock(u, "PATIENT SUPER_ADMIN", "Rescheduling " + action + " " + id);
    var a = visit(id);
    long patient = n(a, "patient"),
      doctor = n(a, "doctor");
    boolean required = a.get("status").equals("RESCHEDULE_REQUIRED");
    boolean admin = u.role.equals("SUPER_ADMIN");
    allow(
      admin
        ? action.equals("propose")
        : patient == u.id &&
            List.of("accept", "reject", "move").contains(action)
    );
    require(
      required ||
        (!admin &&
          action.equals("move") &&
          a.get("status").equals("BOOKED") &&
          time(a, "starts").isAfter(now())),
      "Appointment is not eligible"
    );
    if (action.equals("reject") || action.equals("accept")) {
      var p = db.one(
        "select * from proposals where appointment=? and status='PENDING'",
        id
      );
      require(
        move != null &&
          move.doctor() == n(p, "doctor") &&
          move.starts().equals(time(p, "starts")),
        "Proposal has changed. Refresh and review again."
      );
      db.run(
        "update proposals set status=? where id=?",
        action.equals("accept") ? "ACCEPTED" : "REJECTED",
        p.get("id")
      );
      for (var member : db.rows(
        "select id from users where role='SUPER_ADMIN'"
      ))
        tell(n(member, "id"), "Proposal response · " + action, "rescheduling");
      if (action.equals("reject")) {
        history(id, u.id, "Proposal rejected");
        return;
      }
    }
    require(move != null, "Select a replacement");
    if (action.equals("move")) allow(doctor == move.doctor());
    require(
      db.number(
        "select count(*) from doctors d join doctors o on d.department=o.department and d.specialty=o.specialty where d.user_id=? and o.user_id=?",
        move.doctor(),
        doctor
      ) > 0,
      "Specialty mismatch"
    );
    var slot = check(
      move.doctor(),
      patient,
      n(a, "treatment"),
      move.starts(),
      id
    );
    db.run(
      "update proposals set status='WITHDRAWN' where appointment=? and status='PENDING'",
      id
    );
    if (admin) {
      db.run(
        "insert into proposals(appointment,doctor,starts,status) values(?,?,?,'PENDING')",
        id,
        slot.doctor,
        slot.starts
      );
      history(id, u.id, "Proposed " + slot.doctor + " " + slot.starts);
      tell(
        patient,
        "Review a proposed appointment · " + a.get("ref"),
        "appointments"
      );
    } else {
      history(id, u.id, "Previous time");
      db.run(
        "update appointments set doctor=?,starts=?,ends=?,status='BOOKED' where id=?",
        slot.doctor,
        slot.starts,
        slot.ends,
        id
      );
      history(id, u.id, "Rescheduled");
      notice(id, "RESCHEDULED");
      logAfterCommit("Appointment rescheduling");
      inApp(patient, "New time confirmed · " + a.get("ref"), "appointments");
      tell(slot.doctor, "Visit rescheduled", "history");
      if (doctor != slot.doctor) tell(doctor, "Visit reassigned", "history");
    }
  }

  public void seen(Account u, long id) {
    db.run(
      "update notifications set seen=true where recipient=? and (?=0 or id=?)",
      u.id,
      id,
      id
    );
  }

  public Object read(Account u, String kind) {
    boolean admin = u.role.equals("SUPER_ADMIN"),
      doctor = u.role.equals("DOCTOR");
    String scope = admin
      ? "1=1"
      : doctor
        ? "a.doctor=" + u.id
        : "a.patient=" + u.id;
    return switch (kind) {
      case "me" -> db.one(
        "select id,name,email,phone,dob,role,reminder_emails,? as today,? as local_time from users where id=?",
        today(),
        now().toString(),
        u.id
      );
      case "doctors" -> db.rows(
        "select d.*,u.name,u.active," +
          (admin ? "u.email" : "null email") +
          ",dep.name department_name from doctors d join users u on u.id=d.user_id join departments dep on dep.id=d.department " +
          (admin ? "" : "where active") +
          " order by d.user_id"
      );
      case "departments", "treatments" -> db.rows(
        "select * from " + table(kind) + " order by name"
      );
      case "schedules" -> db.rows("select * from schedules");
      case "blocks" -> db.rows("select * from breaks");
      case "appointments" -> db.rows(
        "select a.id,a.ref,a.starts,a.ends,a.doctor,a.treatment,a.patient,a.status,d.name clinician,p.name patient_name,t.name treatment_name,t.department,dep.name department_name,pr.doctor proposed_doctor,pr.starts proposed_time,q.ticket" +
          (admin ? "" : ",a.reason,p.dob,p.phone") +
          " from appointments a join users d on d.id=a.doctor join users p on p.id=a.patient join treatments t on t.id=a.treatment join departments dep on dep.id=t.department left join proposals pr on pr.appointment=a.id and pr.status='PENDING' left join queue_entries q on q.appointment=a.id where " +
          scope +
          " order by a.starts"
      );
      case "history" -> db.rows(
        "select h.appointment,h.event,h.starts,h.doctor,h.created_at from history h join appointments a on a.id=h.appointment where " +
          scope +
          " order by h.id"
      );
      case "prescriptions", "medicines" -> {
        allow(!admin);
        yield db.rows(
          "select " +
            (kind.equals("medicines") ? "m.*" : "c.*") +
            " from consultations c join appointments a on a.id=c.appointment " +
            (kind.equals("medicines")
              ? "join medicines m on m.consultation=c.id "
              : "") +
            "where " +
            scope
        );
      }
      case "payments" -> {
        allow(!doctor);
        yield db.rows(
          "select p.* from payments p join appointments a on a.id=p.appointment where " +
            scope +
            " order by p.id desc"
        );
      }
      case "queue" -> db.rows(
        "select q.appointment,q.ticket,(select max(x.ticket) from queue_entries x join appointments b on b.id=x.appointment where x.doctor=q.doctor and x.day_of_visit=q.day_of_visit and b.status='IN_CONSULTATION') serving,(select count(*) from queue_entries x join appointments b on b.id=x.appointment where x.doctor=q.doctor and x.day_of_visit=q.day_of_visit and ((x.ticket<q.ticket and b.status='CHECKED_IN') or (x.ticket<>q.ticket and b.status='IN_CONSULTATION'))) ahead,timestampdiff(minute,a.starts,a.ends) duration from queue_entries q join appointments a on a.id=q.appointment where a.status in ('CHECKED_IN','IN_CONSULTATION') and " +
          scope
      );
      case "notifications" -> db.rows(
        "select * from notifications where recipient=? order by id desc",
        u.id
      );
      case "leaves" -> {
        allow(doctor || admin);
        yield db.rows(
          "select * from leave_requests " +
            (admin ? "" : "where doctor=" + u.id) +
            " order by status='PENDING' desc,id desc"
        );
      }
      case "policy" -> db.one("select * from policy");
      case "audit" -> {
        allow(admin);
        yield db.rows(
          "select l.*,u.name from audit_logs l join users u on u.id=l.actor order by l.id desc"
        );
      }
      case "analytics" -> {
        allow(admin);
        yield db.number("select count(*) from users where role='PATIENT'");
      }
      default -> throw new IllegalArgumentException();
    };
  }

  public Map<String, Object> dashboard(Account u) {
    var data = new LinkedHashMap<String, Object>();
    var keys =
      "me doctors departments treatments schedules blocks appointments history notifications queue policy ";
    keys += switch (u.role) {
      case "SUPER_ADMIN" -> "audit analytics payments leaves";
      case "DOCTOR" -> "prescriptions medicines leaves";
      default -> "prescriptions medicines payments";
    };
    for (String key : keys.split(" ")) data.put(key, read(u, key));
    return data;
  }
}
