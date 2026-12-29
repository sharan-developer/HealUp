package com.healup.controller;

import com.healup.dto.Forms.Result;
import com.healup.repository.Store;
import org.springframework.web.bind.annotation.*;

@RestController
public class ApplicationLogs {
  private final Store db;

  public ApplicationLogs(Store db) {
    this.db = db;
  }

  @GetMapping("/api/admin/application-logs")
  public Result applicationLogs() {
    return new Result(db.rows("""
      SELECT id, UNIX_TIMESTAMP(logged_at) * 1000 AS recorded, level, logger, message
      FROM application_logs ORDER BY id DESC LIMIT 200
      """));
  }
}
