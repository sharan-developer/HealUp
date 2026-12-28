package com.healup.controller;

import com.healup.dto.Forms.*;
import com.healup.entity.Account;
import com.healup.service.Hospital;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@org.springframework.validation.annotation.Validated
public class Portal {

  final Hospital h;

  public Portal(Hospital h) {
    this.h = h;
  }

  @GetMapping("/patients/me")
  public Result patient(@AuthenticationPrincipal Account u) {
    return new Result(h.read(u, "me"));
  }

  @GetMapping("/dashboard")
  public Result dashboard(@AuthenticationPrincipal Account u) {
    return new Result(h.dashboard(u));
  }

  @GetMapping(
    "/{kind:doctors|departments|treatments|schedules|appointments|leaves|payments|prescriptions|queue|notifications|analytics|audit|history|me}"
  )
  public Result list(
    @AuthenticationPrincipal Account u,
    @PathVariable String kind,
    @RequestParam(defaultValue = "0") @Min(0) int page,
    @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size,
    @RequestParam(defaultValue = "") String search,
    @RequestParam(defaultValue = "id") String sort
  ) {
    var data = h.read(u, kind);
    if (data instanceof List<?> rows) return new Result(
      rows
        .stream()
        .filter(r -> r.toString().toLowerCase().contains(search.toLowerCase()))
        .sorted(
          Comparator.comparing(r -> String.valueOf(((Map<?, ?>) r).get(sort)))
        )
        .skip((long) page * size)
        .limit(size)
        .toList()
    );
    return new Result(data);
  }

  @GetMapping("/schedules/slots")
  public Result slots(
    @AuthenticationPrincipal Account u,
    @RequestParam long doctor,
    @RequestParam LocalDate date,
    @RequestParam(defaultValue = "0") long skip
  ) {
    return new Result(
      h.slots(doctor, date, u.role.equals("PATIENT") ? u.id : 0, skip)
    );
  }

  public record ReminderPreference(@NotNull Boolean enabled) {}

  @PutMapping("/patients/me/reminders")
  public void reminders(@AuthenticationPrincipal Account u, @Valid @RequestBody ReminderPreference preference) {
    h.reminderPreference(u, preference.enabled());
  }

  @PutMapping("/profile")
  public void profile(
    @AuthenticationPrincipal Account u,
    @Valid @RequestBody Profile f
  ) {
    h.profile(u, f);
  }

  @PostMapping("/admin/doctors")
  public void doctor(
    @AuthenticationPrincipal Account u,
    @Valid @RequestBody Doctor f
  ) {
    h.doctor(u, f);
  }

  @PostMapping("/admin/{kind:departments|treatments}")
  public void catalog(
    @AuthenticationPrincipal Account u,
    @PathVariable String kind,
    @Valid @RequestBody Catalog f
  ) {
    h.catalog(u, kind, f);
  }

  @DeleteMapping("/admin/{kind:departments|treatments}/{id}")
  public void remove(
    @AuthenticationPrincipal Account u,
    @PathVariable String kind,
    @PathVariable long id
  ) {
    h.remove(u, kind, id);
  }

  @PutMapping("/schedules")
  public void schedule(
    @AuthenticationPrincipal Account u,
    @Valid @RequestBody @Size(max = 7) List<@Valid Shift> f
  ) {
    h.schedule(u, f);
  }

  @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
  @PostMapping("/appointments")
  public Result book(
    @AuthenticationPrincipal Account u,
    @Valid @RequestBody Booking f
  ) {
    return new Result(h.book(u, f));
  }

  @PostMapping("/appointments/{id}/{action}")
  public void transition(
    @AuthenticationPrincipal Account u,
    @PathVariable long id,
    @PathVariable String action
  ) {
    h.transition(u, id, action);
  }

  @PostMapping("/consultations/{id}")
  public void finish(
    @AuthenticationPrincipal Account u,
    @PathVariable long id,
    @Valid @RequestBody Notes f
  ) {
    h.finish(u, id, f);
  }

  @PostMapping("/payments/{id}")
  public void pay(@AuthenticationPrincipal Account u, @PathVariable long id) {
    h.pay(u, id);
  }

  @PutMapping("/admin/policy")
  public void policy(
    @AuthenticationPrincipal Account u,
    @Valid @RequestBody Policy f
  ) {
    h.policy(u, f);
  }

  @PostMapping("/leaves")
  public void apply(
    @AuthenticationPrincipal Account u,
    @Valid @RequestBody Leave f
  ) {
    h.apply(u, f);
  }

  @PostMapping("/admin/leaves/{id}")
  public void decide(
    @AuthenticationPrincipal Account u,
    @PathVariable long id,
    @Valid @RequestBody Decision f
  ) {
    h.decide(u, id, f);
  }

  @GetMapping("/rescheduling/{id}")
  public Result suggestions(
    @AuthenticationPrincipal Account u,
    @PathVariable long id
  ) {
    return new Result(h.alternatives(u, id));
  }

  @PostMapping("/rescheduling/{id}/{action}")
  public void move(
    @AuthenticationPrincipal Account u,
    @PathVariable long id,
    @PathVariable String action,
    @Valid @RequestBody Move f
  ) {
    h.move(u, id, f, action);
  }

  @PutMapping("/notifications/{id}")
  public void seen(@AuthenticationPrincipal Account u, @PathVariable long id) {
    h.seen(u, id);
  }
}
