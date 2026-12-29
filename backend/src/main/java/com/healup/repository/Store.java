package com.healup.repository;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

@org.springframework.stereotype.Repository
public class Store {
  private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(Store.class);

  private <T> T execute(java.util.function.Supplier<T> operation) {
    try {
      return operation.get();
    } catch (org.springframework.dao.EmptyResultDataAccessException |
             org.springframework.dao.DataIntegrityViolationException expected) {
      throw expected; // Problems handles these as 404/409.
    } catch (org.springframework.dao.DataAccessException failure) {
      log.error("Database operation failed");
      throw failure;
    }
  }

  private final JdbcTemplate db;

  public Store(JdbcTemplate db) {
    this.db = db;
  }

  public int run(String sql, Object... args) {
    return execute(() -> db.update(sql, args));
  }

  public long add(String sql, Object... args) {
    run(sql, args);
    return number("select last_insert_id()");
  }

  public long number(String sql, Object... args) {
    return execute(() -> db.queryForObject(sql, Long.class, args));
  }

  public List<Map<String, Object>> rows(String sql, Object... args) {
    return execute(() -> db.queryForList(sql, args));
  }

  public Map<String, Object> one(String sql, Object... args) {
    return execute(() -> db.queryForMap(sql, args));
  }
}
