package com.healup.service;

import static com.healup.exception.Problems.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.healup.dto.Forms.*;
import com.healup.entity.Account;
import com.healup.repository.Accounts;
import com.healup.repository.Store;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.stereotype.Service;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(
  properties = {
    "spring.datasource.url=jdbc:mysql://localhost:${TEST_PORT:3307}/healup_test?allowPublicKeyRetrieval=true&useSSL=false",
    "spring.mail.host=",
    "reminders.minutes=1440,60,15",
    "reminders.demo=false",
    "JWT_SECRET=test-only-012345678901234567890123456",
  }
)
@ActiveProfiles("dev")
class HospitalTest {

  @DynamicPropertySource
  static void localDatabase(DynamicPropertyRegistry registry) throws IOException {
    Path file = Path.of("../.env");
    if (!Files.isRegularFile(file)) return;
    Properties local = new Properties();
    try (var reader = Files.newBufferedReader(file)) {
      local.load(reader);
    }
    // Only supply missing connection settings. Keep the test schema fixed.
    Map.of("DB_USER", "DB_USER", "DB_PASSWORD", "DB_PASSWORD", "TEST_PORT", "MYSQL_PORT")
      .forEach((key, source) -> {
        if (System.getenv(key) == null && System.getProperty(key) == null &&
            local.containsKey(source)) {
          registry.add(key, () -> local.getProperty(source));
        }
      });
  }

  @Autowired
  Hospital h;

  @Autowired
  Identity auth;

  @Autowired
  Store db;

  Account p, q, d, a;
  long t, dep;
  LocalDate date;

  String key() {
    return UUID.randomUUID().toString().substring(0, 12);
  }

  Account register() {
    return auth.register(
      new Signup(
        "Test",
        key() + "@test.org",
        "9000000000",
        LocalDate.of(1995, 1, 1),
        "Testing123"
      )
    );
  }

  Account doctor() {
    String email = key() + "@test.org";
    h.doctor(
      a,
      new Doctor(
        null,
        "Test",
        email,
        "Testing123",
        dep,
        "General",
        "MD",
        5,
        java.math.BigDecimal.TEN,
        true
      )
    );
    Account u = auth.login(new Login(email, "Testing123"));
    var shifts = new ArrayList<Shift>();
    for (int i = 1; i <= 7; i++) shifts.add(
      new Shift(
        i,
        LocalTime.of(9, 0),
        LocalTime.of(18, 0),
        30,
        List.of(new Block(LocalTime.NOON, LocalTime.of(13, 0)))
      )
    );
    h.schedule(u, shifts);
    return u;
  }

  @BeforeEach
  void setup() {
    a = auth.login(new Login("admin@vitalis.test", "Vitalis!26"));
    date = h.today().plusDays(15);
    if (date.getDayOfYear() > 348) date = date.plusDays(18);
    String name = key();
    h.catalog(a, "departments", new Catalog(null, name, 0, ""));
    dep = db.number("select id from departments where name=?", name);
    h.catalog(a, "treatments", new Catalog(null, name, dep, "Review"));
    t = db.number("select id from treatments where name=?", name);
    d = doctor();
    p = register();
    q = register();
  }

  Booking book(int hour) {
    return new Booking(d.id, t, date.atTime(hour, 0), "Review", "HOSPITAL");
  }

  void deny(org.junit.jupiter.api.function.Executable f) {
    assertThrows(ResponseStatusException.class, f);
  }

  @Test
  void access() {
    assertEquals(p.id, auth.login(new Login(p.email, "Testing123")).id);
    deny(() ->
      auth.register(
        new Signup("Test", p.email, "9000000000", date, "Testing123")
      )
    );
    deny(() -> auth.login(new Login(p.email, "WrongPassword")));
    deny(() -> h.read(p, "audit"));
    deny(() -> h.book(d, book(9)));
    var store = mock(Store.class);
    var service = new Hospital(store, auth, null);
    deny(() -> service.read(a, "medicines"));
    verifyNoInteractions(store);
  }

  @Test
  void race() throws Exception {
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var jobs = List.of(p, q)
        .stream()
        .map(patient ->
          pool.submit(() -> {
            gate.await();
            try {
              h.book(patient, book(9));
              return 201;
            } catch (ResponseStatusException e) {
              return e.getStatusCode().value();
            }
          })
        )
        .toList();
      assertEquals(
        Set.of(201, 409),
        Set.of(jobs.get(0).get(), jobs.get(1).get())
      );
    }
  }

  @Test
  void timesAndPayment() {
    for (int hour : new int[] { 7, 12, 19 }) deny(() -> h.book(p, book(hour)));
    long id = h.book(p, book(9));
    deny(() -> h.pay(q, id));
    h.pay(p, id);
    deny(() -> h.pay(p, id));
    assertEquals(
      1,
      db.number(
        "select count(*) from payments where appointment=? and paid_at is not null",
        id
      )
    );
    deny(() -> h.book(q, book(9)));
    deny(() -> h.transition(q, id, "CANCELLED"));
    date = date.minusYears(1);
    deny(() -> h.book(p, book(9)));
  }

  long request() {
    h.apply(d, new Leave(date, date, "Travel"));
    return db.number("select max(id) from leave_requests where doctor=?", d.id);
  }

  @Test
  void alternatives() {
    var alt = doctor();
    long id = h.book(p, book(9)),
      second = h.book(q, book(10));
    long leave = request();
    deny(this::request);
    h.decide(a, leave, new Decision(true, "OK"));
    deny(() -> h.book(p, book(11)));
    var best = h.alternatives(a, id).getFirst();
    assertEquals(alt.id.longValue(), best.doctor());
    var move = new Move(alt.id, best.starts());
    h.move(a, id, move, "propose");
    h.move(a, second, move, "propose");
    h.move(p, id, move, "accept");
    deny(() -> h.move(q, second, move, "accept"));
    h.move(q, second, move, "reject");
    assertEquals("RESCHEDULE_REQUIRED", h.visit(second).get("status"));
  }

  @Test
  void limits() {
    h.decide(a, request(), new Decision(false, "Review"));
    h.book(p, book(10));
    deny(() -> h.apply(d, new Leave(date, date.plusDays(3), "Trip")));
    for (int i = 0; i < 4; i++) h.apply(
      d,
      new Leave(date.plusDays(4 * i), date.plusDays(4 * i + 2), "Break")
    );
    deny(() ->
      h.apply(d, new Leave(date.plusDays(16), date.plusDays(16), "Extra"))
    );
  }

  @Test
  void prescription() {
    long id = h.book(p, book(9));
    db.run(
      "update appointments set starts=?,ends=? where id=?",
      h.today().atTime(9, 0),
      h.today().atTime(9, 30),
      id
    );
    h.transition(d, id, "CHECKED_IN");
    h.transition(d, id, "IN_CONSULTATION");
    var notes = new Notes(
      "Demo",
      "Example",
      "Training",
      "",
      null,
      List.of(new Medicine("Example", "Demo", "Demo", "Demo", ""))
    );
    deny(() -> h.finish(q, id, notes));
    h.finish(d, id, notes);
    assertEquals(1, ((List<?>) h.read(p, "medicines")).size());
    assertTrue(((List<?>) h.read(q, "prescriptions")).isEmpty());
  }

  @Autowired
  AppointmentReminderService reminders;

  @Autowired
  org.springframework.context.ApplicationEventPublisher publisher;

  @Autowired
  org.springframework.transaction.PlatformTransactionManager manager;

  @Autowired
  org.springframework.core.env.Environment environment;

  long count(long id, String status) {
    return db.number(
      "select count(*) from appointment_reminders where appointment_id=? and status=?",
      id,
      status
    );
  }

  long confirmation(long id) {
    return db.number(
      "select id from appointment_reminders where appointment_id=? and reminder_type='CONFIRMATION'",
      id
    );
  }

  AppointmentReminderService worker(AppointmentEmail transport) {
    return new AppointmentReminderService(
      db,
      transport,
      publisher,
      manager,
      environment,
      List.of(1440, 60, 15),
      true,
      2,
      "Asia/Kolkata"
    );
  }

  @Test
  void reminderPlanIsIdempotentAndSkipsPastOffsets() {
    long id = h.book(p, book(9));
    assertEquals(4, count(id, "PENDING"));
    for (int minutes : new int[] { 1440, 60, 15 }) {
      assertEquals(
        minutes,
        db.number(
          "select timestampdiff(minute,scheduled_at,appointment_time) from appointment_reminders where appointment_id=? and reminder_type=?",
          id,
          "BEFORE_" + minutes
        )
      );
    }
    reminders.reconcile();
    reminders.reconcile();
    assertEquals(4, count(id, "PENDING"));
    var near = h.now().plusMinutes(10).withNano(0);
    db.run(
      "update appointments set starts=?,ends=? where id=?",
      near,
      near.plusMinutes(30),
      id
    );
    new org.springframework.transaction.support.TransactionTemplate(
      manager
    ).executeWithoutResult(tx ->
      worker(mock(AppointmentEmail.class)).changed(
        new AppointmentReminderService.Change(id, "RESCHEDULED")
      )
    );
    assertEquals(2, count(id, "PENDING"));
    assertEquals(
      1,
      db.number(
        "select count(*) from appointment_reminders where appointment_id=? and reminder_type='BEFORE_2'",
        id
      )
    );
  }

  @Test
  void optOutAndCancellation() {
    long id = h.book(p, book(9));
    h.reminderPreference(p, false);
    assertEquals(1, count(id, "PENDING"));
    assertEquals(3, count(id, "CANCELLED"));
    deny(() -> h.reminderPreference(d, true));
    h.reminderPreference(p, true);
    assertEquals(4, count(id, "PENDING"));
    h.transition(p, id, "CANCELLED");
    assertEquals(4, count(id, "CANCELLED"));
    assertEquals(1, count(id, "PENDING"));
    assertEquals(
      "CANCELLATION",
      db
        .one(
          "select reminder_type from appointment_reminders where appointment_id=? and status='PENDING'",
          id
        )
        .get("reminder_type")
    );
  }

  @Test
  void rescheduleBuildsNewRevision() {
    long id = h.book(p, book(9));
    var replacement = date.plusDays(1).atTime(10, 0);
    h.move(p, id, new Move(d.id, replacement), "move");
    assertEquals(4, count(id, "CANCELLED"));
    assertEquals(
      4,
      db.number(
        "select count(*) from appointment_reminders where appointment_id=? and revision=1 and appointment_time=? and status='PENDING'",
        id,
        replacement
      )
    );
    assertEquals(
      1,
      db.number(
        "select count(*) from appointment_reminders where appointment_id=? and reminder_type='RESCHEDULED'",
        id
      )
    );
  }

  @Test
  void expiredAndUnconfiguredDeliveriesAreSafe() {
    long id = h.book(p, book(9));
    reminders.tick();
    assertEquals(4, count(id, "PENDING"));
    db.run(
      "update appointment_reminders set appointment_time=? where appointment_id=?",
      h.now().minusMinutes(1),
      id
    );
    reminders.tick();
    assertEquals(4, count(id, "EXPIRED"));
    assertEquals("BOOKED", h.visit(id).get("status"));
  }

  @Test
  void concurrentWorkersSendOnce() throws Exception {
    long id = h.book(p, book(9)),
      job = confirmation(id);
    var transport = mock(AppointmentEmail.class);
    var w = worker(transport);
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<Void> call = () -> {
        gate.await();
        w.deliver(job);
        return null;
      };
      for (var future : pool.invokeAll(List.of(call, call))) future.get();
    }
    verify(transport, times(1)).send(
      eq("CONFIRMATION"),
      eq(p.name),
      eq(p.email),
      any()
    );
    assertEquals(1, count(id, "SENT"));
  }

  @Test
  void demoAddressesNeverReachSmtp() {
    var accounts = mock(Accounts.class);
    var sender = mock(org.springframework.mail.javamail.JavaMailSender.class);
    var alerts = new Mail(accounts, sender, new com.healup.Brand("HealUp","Hospital","Care","desk@healup.test"));
    alerts.host = "localhost";
    alerts.from = "sender@example.org";
    when(accounts.findById(d.id)).thenReturn(Optional.of(d));
    d.email = "doctor@vitalis.test";
    alerts.send(new Mail.Alert(d.id));
    verifyNoInteractions(sender);
    assertTrue(Mail.canEmail("patient@example.org"));

    long id = h.book(p,book(9));
    db.run("update users set email=? where id=?",key()+"@HealUp.TEST",p.id);
    var transport = mock(AppointmentEmail.class);
    var w = worker(transport);
    w.deliver(confirmation(id));
    w.deliver(confirmation(id));
    assertEquals(1,count(id,"SKIPPED"));
    verifyNoInteractions(transport);
  }

  @Test
  void boundedRetryAndStaleVisit() throws Exception {
    long id = h.book(p, book(9)),
      job = confirmation(id);
    var transport = mock(AppointmentEmail.class);
    doThrow(new RuntimeException("SMTP unavailable"))
      .when(transport)
      .send(any(), any(), any(), any());
    var w = worker(transport);
    for (int i = 0; i < 5; i++) {
      db.run(
        "update appointment_reminders set next_attempt_at=? where id=?",
        h.now().minusSeconds(1),
        job
      );
      w.deliver(job);
    }
    verify(transport, times(3)).send(any(), any(), any(), any());
    assertEquals(1, count(id, "FAILED"));
    assertEquals(
      2,
      db.number("select retry_count from appointment_reminders where id=?", job)
    );
    assertEquals("BOOKED", h.visit(id).get("status"));
    long second = h.book(q, book(10));
    db.run("update appointments set status='COMPLETED' where id=?", second);
    w.deliver(confirmation(second));
    assertEquals(1, count(second, "CANCELLED"));
    verifyNoMoreInteractions(transport);
  }
}
