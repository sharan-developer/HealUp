package com.healup.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthEndpoint;

class MonitoringTest {
  @Test
  void countsOnlyApiTrafficAndHandlesMissingGauges() {
    var health = mock(HealthEndpoint.class);
    when(health.healthForPath("db")).thenReturn(Health.down().build());
    var registry = new SimpleMeterRegistry();
    try {
      var monitoring = new Monitoring(health, registry);
      assertNull(monitoring.monitoring().data().meanMs());
      for (String status : new String[]{"200","409","500"}) {
        registry.timer("http.server.requests","uri","/api/appointments","status",status)
            .record(Duration.ofMillis(50));
      }
      registry.timer("http.server.requests","uri","/api/admin/monitoring","status","200")
          .record(Duration.ofSeconds(2));
      var data = monitoring.monitoring().data();
      assertEquals("DOWN", data.database());
      assertEquals(3, data.requests());
      assertEquals(1, data.clientErrors());
      assertEquals(1, data.serverErrors());
      assertEquals(50, data.meanMs(), 0.01);
      assertNull(data.cpuPercent());
    } finally {
      registry.close();
    }
  }
}
