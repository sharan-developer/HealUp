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

@RestController
@RequestMapping("/api/auth")
public class Auth {

  final Identity identity;
  final Access access;
  final Store db;

  public Auth(Identity identity, Access access, Store db) {
    this.identity = identity;
    this.access = access;
    this.db = db;
  }

  @GetMapping("/csrf")
  public Object csrf(org.springframework.security.web.csrf.CsrfToken token) {
    return java.util.Map.of("token", token.getToken());
  }

  @PostMapping("/login")
  public Result login(
    @Valid @RequestBody Login f,
    HttpServletRequest r,
    HttpServletResponse s
  ) {
    identity.limit(r.getRemoteAddr());
    var u = identity.login(f);
    access.cookie(s, u);
    return new Result(u.role);
  }

  @PostMapping("/register")
  @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
  public Result register(
    @Valid @RequestBody Signup f,
    HttpServletRequest r,
    HttpServletResponse s
  ) {
    identity.limit(r.getRemoteAddr());
    var u = identity.register(f);
    access.cookie(s, u);
    return new Result(u.role);
  }

  @PostMapping("/logout")
  public void logout(
    @AuthenticationPrincipal Account u,
    HttpServletResponse s
  ) {
    db.run("update users set revision=revision+1 where id=?", u.id);
    access.cookie(s, null);
  }
}
