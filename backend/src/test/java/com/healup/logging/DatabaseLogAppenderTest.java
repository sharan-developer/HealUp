package com.healup.logging;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class DatabaseLogAppenderTest {
  private ILoggingEvent event(String message) {
    var event = mock(ILoggingEvent.class);
    when(event.getLoggerName()).thenReturn("com.healup.controller.Auth");
    when(event.getFormattedMessage()).thenReturn(message);
    when(event.getLevel()).thenReturn(Level.INFO);
    return event;
  }

  @Test
  void writesOnlyApprovedMessagesAndNeverReadsExceptionDetails() {
    var writes = new ArrayList<String>();
    var appender = new DatabaseLogAppender(new JdbcTemplate() {
      @Override public int update(String sql, Object... values) {
        writes.add(Arrays.toString(values));
        return 1;
      }
    });
    var login = event("Login successful for role: PATIENT");
    try {
      appender.start();
      appender.doAppend(event("Login successful for role: PATIENT\nprivate@example.test"));
      appender.doAppend(event("SELECT * FROM users"));
      appender.doAppend(login);
    } finally {
      appender.detach();
    }
    assertEquals(1, writes.size());
    assertTrue(writes.getFirst().contains("Login successful for role: PATIENT"));
    verify(login, never()).getThrowableProxy();
    verify(login, never()).getMDCPropertyMap();
  }
}
