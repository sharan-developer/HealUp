package com.healup.service;

import static com.healup.exception.Problems.*;

import com.healup.dto.Forms.*;
import com.healup.entity.Account;
import com.healup.repository.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class Identity {

  final Accounts users;
  final BCryptPasswordEncoder hash;
  final Store db;

  public Identity(Accounts users, BCryptPasswordEncoder hash, Store db) {
    this.users = users;
    this.hash = hash;
    this.db = db;
  }

  private final Map<String, Integer> attempts = new HashMap<>();
  long minute;

  public synchronized void limit(String address) {
    long now = System.currentTimeMillis() / 60000;
    if (minute != now) {
      attempts.clear();
      minute = now;
    }
    if (
      attempts.merge(address, 1, Integer::sum) > 30
    ) throw new ResponseStatusException(
      HttpStatus.TOO_MANY_REQUESTS,
      "Please retry in a minute"
    );
  }

  public Account create(
    String name,
    String email,
    String password,
    String role,
    String phone,
    java.time.LocalDate dob
  ) {
    require(
      password != null &&
        password.length() >= 8 &&
        password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72,
      "Use 8 to 72 password bytes"
    );
    email = email.trim().toLowerCase(Locale.ROOT);
    require(users.findByEmail(email) == null, "Email already registered");
    var u = new Account();
    u.name = name;
    u.email = email;
    u.role = role;
    u.password = hash.encode(password);
    u.phone = phone;
    u.dob = dob;
    return users.saveAndFlush(u);
  }

  @Transactional
  public Account register(Signup f) {
    return create(
      f.name(),
      f.email(),
      f.password(),
      "PATIENT",
      f.phone(),
      f.dob()
    );
  }

  public Account login(Login f) {
    var u = users.findByEmail(f.email().toLowerCase(Locale.ROOT));
    if (
      u == null ||
      !u.active ||
      f.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length >
        72 ||
      !hash.matches(f.password(), u.password)
    ) throw new ResponseStatusException(
      HttpStatus.UNAUTHORIZED,
      "Incorrect credentials or inactive account"
    );
    if (f.portal() != null && !u.role.equals(f.portal())) {
      throw new ResponseStatusException(
        HttpStatus.UNAUTHORIZED,
        "This account belongs to another portal. Select the correct sign-in option."
      );
    }
    db.run("insert into audit_logs(actor,event) values(?,'Sign in')", u.id);
    return u;
  }
}
