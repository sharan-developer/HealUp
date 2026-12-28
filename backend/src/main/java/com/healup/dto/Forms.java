package com.healup.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;

public class Forms {

  public record Login(
    @NotBlank @Email @Size(max = 180) String email,
    @NotBlank String password,
    @Pattern(regexp = "PATIENT|DOCTOR|SUPER_ADMIN") String portal
  ) {
    public Login(String email, String password) {
      this(email, password, null);
    }
  }

  public record Signup(
    @NotBlank @Size(max = 120) String name,
    @NotBlank @Email @Size(max = 180) String email,
    @NotNull @Pattern(regexp = "[+0-9 ]{7,20}") String phone,
    @NotNull @Past LocalDate dob,
    @NotBlank @Size(min = 8, max = 64) String password
  ) {}

  public record Profile(
    @NotBlank @Size(max = 120) String name,
    @NotNull @Pattern(regexp = "[+0-9 ]{7,20}") String phone
  ) {}

  public record Doctor(
    Long id,
    @NotBlank @Size(max = 120) String name,
    @Email @NotBlank String email,
    String password,
    long department,
    @NotBlank String specialty,
    @NotBlank String qualification,
    @Min(0) @Max(80) int experience,
    @NotNull
    @Positive
    @Digits(integer = 8, fraction = 2)
    java.math.BigDecimal fee,
    boolean active
  ) {}

  public record Catalog(
    Long id,
    @NotBlank String name,
    long department,
    String description
  ) {}

  public record Block(@NotNull LocalTime start, @NotNull LocalTime end) {}

  public record Shift(
    @Min(1) @Max(7) int weekday,
    @NotNull LocalTime start,
    @NotNull LocalTime end,
    @Min(5) @Max(180) int minutes,
    @NotNull List<@Valid Block> breaks
  ) {}

  public record Booking(
    long doctor,
    long treatment,
    @NotNull LocalDateTime starts,
    @NotBlank @Size(max = 1500) String reason,
    @NotNull @Pattern(regexp = "ONLINE|HOSPITAL") String method
  ) {}

  public record Move(long doctor, @NotNull LocalDateTime starts) {}

  public record Leave(
    @NotNull LocalDate starts,
    @NotNull LocalDate ends,
    @NotBlank String reason
  ) {}

  public record Decision(boolean approve, @NotBlank String remarks) {}

  public record Policy(
    @Min(1) @Max(365) int annual,
    @Min(1) @Max(365) int consecutive
  ) {}

  public record Medicine(
    @NotBlank String name,
    @NotBlank String dosage,
    @NotBlank String frequency,
    @NotBlank String duration,
    @NotNull String instructions
  ) {}

  public record Notes(
    @NotBlank String symptoms,
    @NotBlank String diagnosis,
    @NotBlank String notes,
    @NotNull String advice,
    LocalDate followUp,
    @NotNull List<@Valid Medicine> medicines
  ) {}

  public record Result(Object data) {}
}
