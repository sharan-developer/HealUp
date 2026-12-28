package com.healup.repository;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

@org.springframework.stereotype.Repository
public class Store {

  private final JdbcTemplate db;

  public Store(JdbcTemplate db) {
    this.db = db;
  }

  public int run(String sql, Object... args) {
    return db.update(sql, args);
  }

  public long add(String sql, Object... args) {
    run(sql, args);
    return number("select last_insert_id()");
  }

  public long number(String sql, Object... args) {
    return db.queryForObject(sql, Long.class, args);
  }

  public List<Map<String, Object>> rows(String sql, Object... args) {
    return db.queryForList(sql, args);
  }

  public Map<String, Object> one(String sql, Object... args) {
    return db.queryForMap(sql, args);
  }
}
