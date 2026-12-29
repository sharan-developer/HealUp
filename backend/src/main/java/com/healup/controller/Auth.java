package com.healup.controller;

import com.healup.dto.Forms.*;
import com.healup.entity.Account;
import com.healup.repository.Store;
import com.healup.security.Access;
import com.healup.service.Identity;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/auth")
public class Auth {

  private static final Logger logger =
      LoggerFactory.getLogger(Auth.class);

  final Identity identity;
  final Access access;
  final Store db;

  public Auth(Identity identity, Access access, Store db) {
    this.identity = identity;
    this.access = access;
    this.db = db;
  }

  @GetMapping("/csrf")
  public java.util.Map<String, String> csrf(
    @io.swagger.v3.oas.annotations.Parameter(hidden = true)
    org.springframework.security.web.csrf.CsrfToken token
  ) {
    logger.trace("Processing CSRF token request");

    return java.util.Map.of("token", token.getToken());
  }

  @PostMapping("/login")
  public Result login(
    @Valid @RequestBody Login f,
    HttpServletRequest r,
    HttpServletResponse s
  ) {
    logger.debug("Processing login request");

    identity.limit(r.getRemoteAddr());
    var u = identity.login(f);
    access.cookie(s, u);

    logger.info("Login successful for role: {}", u.role);

    return new Result(u.role);
  }

  @PostMapping("/register")
  @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
  public Result register(
    @Valid @RequestBody Signup f,
    HttpServletRequest r,
    HttpServletResponse s
  ) {
    logger.debug("Processing registration request");

    identity.limit(r.getRemoteAddr());
    var u = identity.register(f);
    access.cookie(s, u);

    logger.info("User registered successfully with role: {}", u.role);

    return new Result(u.role);
  }

  @PostMapping("/logout")
  public void logout(
    @AuthenticationPrincipal Account u,
    HttpServletResponse s
  ) {
    logger.debug("Processing logout request");

    db.run("update users set revision=revision+1 where id=?", u.id);
    access.cookie(s, null);

    logger.info("Logout successful for role: {}", u.role);
  }
}