package com.healup.exception;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class Problems {

  public static void require(boolean ok, String message) {
    if (!ok) throw new ResponseStatusException(HttpStatus.CONFLICT, message);
  }

  public static void allow(boolean ok) {
    if (!ok) throw new ResponseStatusException(
      HttpStatus.FORBIDDEN,
      "Access denied"
    );
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<?> problem(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode()).body(
      Map.of("message", e.getReason())
    );
  }

  @ExceptionHandler(
    org.springframework.dao.EmptyResultDataAccessException.class
  )
  @ResponseStatus(HttpStatus.NOT_FOUND)
  Map<String, String> missing() {
    return Map.of("message", "Record unavailable");
  }

  @ExceptionHandler(
    org.springframework.dao.DataIntegrityViolationException.class
  )
  @ResponseStatus(HttpStatus.CONFLICT)
  Map<String, String> duplicate() {
    return Map.of(
      "message",
      "Duplicate or linked record. Check email, slot and related records."
    );
  }

  @ExceptionHandler({
    jakarta.validation.ConstraintViolationException.class,
    IllegalArgumentException.class,
    org.springframework.web.bind.MethodArgumentNotValidException.class,
    java.time.DateTimeException.class,
    org.springframework.http.converter.HttpMessageNotReadableException.class,
  })
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  Map<String, String> invalid() {
    return Map.of("message", "Check the required fields and formats.");
  }
}
