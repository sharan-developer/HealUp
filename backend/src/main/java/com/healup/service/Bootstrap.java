package com.healup.service;

import static com.healup.exception.Problems.*;

import com.healup.dto.Forms.*;
import com.healup.entity.Account;
import com.healup.repository.Store;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class Bootstrap implements org.springframework.boot.ApplicationRunner {

  final Hospital h;
  final Store db;
  final Identity identity;

  public Bootstrap(Hospital h, Store db, Identity identity) {
    this.h = h;
    this.db = db;
    this.identity = identity;
  }

  @Value("${ADMIN_EMAIL:}")
  String email;

  @Value("${ADMIN_PASSWORD:}")
  String password;

  @org.springframework.beans.factory.annotation.Autowired
  org.springframework.core.env.Environment env;

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void run(org.springframework.boot.ApplicationArguments args) {
    if (db.number("select count(*) from users") != 0) return;
    boolean demo = env.matchesProfiles("dev");
    if (!demo) {
      require(email.contains("@"), "Configure ADMIN_EMAIL");
      identity.create(
        "Administrator",
        email,
        password,
        "SUPER_ADMIN",
        null,
        null
      );
      return;
    }
    String pass = "Vitalis!26";
    var admin = identity.create(
      "Anika Mehra",
      "admin@vitalis.test",
      pass,
      "SUPER_ADMIN",
      null,
      null
    );
    var today = h.today();
    var doctors = new ArrayList<Account>();
    var patients = new ArrayList<Account>();
    String[] names =
      "Arjun Sharma,Meera Rao,Kabir Sethi,Nisha Sen,Vikram Das,Kavya Roy,Dev Patel,Riya Kapoor,Aditya Singh,Ananya Shah,Rohan Jain,Sana Ali".split(
        ","
      );
    String[] treatments = {
      "Heart consultation|ECG review|Cardiac follow-up",
      "Neurology visit|Headache consultation|Nerve study review",
      "Skin consultation|Dermatology follow-up|Skin screening",
      "Joint consultation|Sports injury review",
      "Child wellness visit|Pediatric follow-up",
      "General consultation|Preventive care",
    };
    var services = new ArrayList<Long>();
    int i = 0;
    for (String dep : "Cardiology,Neurology,Dermatology,Orthopedics,Pediatrics,General Medicine".split(
      ","
    )) {
      long department = db.add("insert into departments(name) values(?)", dep);
      long first = 0;
      for (String name : treatments[i / 2].split("[|]")) {
        long t = db.add(
          "insert into treatments(department,name,description) values(?,?,?)",
          department,
          name,
          "Meet a " +
            dep +
            " specialist for a " +
            name.toLowerCase() +
            " and discuss your next steps."
        );
        if (first == 0) first = t;
      }
      for (int j = 0; j < 2; j++) {
        var d = identity.create(
          "Dr. " + names[i],
          (i == 0 ? "doctor" : "doctor" + (i + 1)) + "@vitalis.test",
          pass,
          "DOCTOR",
          null,
          null
        );
        doctors.add(d);
        services.add(first);
        db.run(
          "insert into doctors(user_id,department,specialty,qualification,experience,fee,photo) values(?,?,?,?,?,?,?)",
          d.id,
          department,
          dep,
          "MBBS, " + (dep.equals("Orthopedics") ? "MS" : "MD"),
          9 + i,
          650 + 50 * i,
          i + 2
        );
        for (int day = 1; day <= 7; day++) {
          long s = db.add(
            "insert into schedules(doctor,weekday,start_time,end_time,minutes) values(?,?,'09:00','19:00',30)",
            d.id,
            day
          );
          db.run(
            "insert into breaks(schedule_id,start_time,end_time) values(?,'13:00','14:00')",
            s
          );
        }
        i++;
      }
    }
    i = 0;
    for (String name : "Aarav Mehta,Diya Iyer,Samir Anand,Leela Nair,Veer Malik,Asha Joshi,Neil Paul,Anil Bose,Tara Goel,Aman Roy,Ira Shah,Raj Desai,Kiran Batra,Sneha Jain,Nikhil Kumar,Uday Rao,Ravi Gupta,Neha Verma,Priya Sinha,Nina Khan,Arun Sen,Leena Das,Jay Kapoor,Pooja Patel,Vijay Suri,Anu Misra,Vivek Garg,Amit Bhatia,Manav Gill,Sara Ali".split(
      ","
    )) {
      patients.add(
        identity.create(
          name,
          (i == 0 ? "patient" : "patient" + (i + 1)) + "@vitalis.test",
          pass,
          "PATIENT",
          "90000000" + String.format("%02d", i),
          LocalDate.of(1994 - (i % 16), 1 + (i % 12), 12)
        )
      );
      i++;
    }
    for (i = 0; i < 84; i++) {
      int index = i < 12 ? 0 : i % 12;
      int day =
        i < 6 ? 1 : i < 12 ? 0 : i < 60 ? -(i - 12) / 6 - 1 : 2 + (i - 60) / 6;
      var starts = today
        .plusDays(day)
        .atTime(9, 0)
        .plusMinutes(30L * (i % 6));
      var patient = patients.get(i % 30);
      var d = doctors.get(index);
      String status =
        day >= 0
          ? "BOOKED"
          : i % 7 == 0
            ? "CANCELLED"
            : i % 11 == 0
              ? "NO_SHOW"
              : "COMPLETED";
      long id = db.add(
        "insert into appointments(doctor,patient,starts,ends,treatment,status,reason,ref) values(?,?,?,?,?,?,?,?)",
        d.id,
        patient.id,
        starts,
        starts.plusMinutes(30),
        services.get(index),
        status,
        "Routine review",
        "V-DEMO-" + (100 + i)
      );
      db.run(
        "insert into payments(appointment,amount,method,paid_at) values(?,?,?,?)",
        id,
        650 + 50 * index,
        day < 0 ? "ONLINE" : "HOSPITAL",
        status.equals("COMPLETED") ? starts : null
      );
      h.history(id, admin.id, "Demo · " + status);
      if (status.equals("COMPLETED")) {
        long c = db.add(
          "insert into consultations(appointment,symptoms,diagnosis,notes,advice,follow_up) values(?,?,?,?,?,?)",
          id,
          "Fictional case",
          "Demo review",
          "Routine visit recorded for training.",
          "Demo only",
          today.plusDays(10)
        );
        db.run(
          "insert into medicines(consultation,name,dosage,frequency,duration,instructions) values(?,'Example A','Demo','Example only','Demo','Fictional entry. Do not use.')",
          c
        );
      }
      if (day >= 0) db.run(
        "insert into notifications(recipient,message,page) values(?,?,'appointments')",
        patient.id,
        "Visit confirmed · V-DEMO-" + (100 + i)
      );
    }
    db.run(
      "insert into leave_requests(doctor,starts,ends,reason,status) values(?,?,?,'Conference','PENDING'),(?,?,?,'Personal','APPROVED')",
      doctors.getFirst().id,
      today.plusDays(1),
      today.plusDays(1),
      doctors.get(4).id,
      today.plusDays(12),
      today.plusDays(12)
    );
    db.run(
      "insert into notifications(recipient,message,page) values(?,'Review leave impact','leave')",
      admin.id
    );
  }
}
