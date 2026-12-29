package com.healup.controller;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class Monitoring {
  private final HealthEndpoint health;
  private final MeterRegistry registry;

  public Monitoring(HealthEndpoint health, MeterRegistry registry) {
    this.health = health;
    this.registry = registry;
  }

  public record Snapshot(
    String database, long uptimeSeconds, Double cpuPercent,
    long heapUsed, long heapMax, Integer activeConnections, Integer maxConnections,
    long requests, long clientErrors, long serverErrors, Double meanMs
  ) {}

  public record Response(Snapshot data) {}

  @GetMapping("/api/admin/monitoring")
  public Response monitoring() {
    var db = health.healthForPath("db");
    var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
    var cpu = gauge("process.cpu.usage");
    long count = 0, client = 0, server = 0;
    double elapsed = 0;
    // Aggregate completed requests only. Do not publish paths, tags or exception data.
    for (var timer : registry.find("http.server.requests").timers()) {
      String uri = timer.getId().getTag("uri");
      if (uri == null || !uri.startsWith("/api/") || uri.equals("/api/admin/monitoring")) continue;
      long requests = timer.count();
      count += requests;
      elapsed += timer.totalTime(TimeUnit.MILLISECONDS);
      String status = timer.getId().getTag("status");
      if (status != null && status.startsWith("4")) client += requests;
      if (status != null && status.startsWith("5")) server += requests;
    }
    return new Response(new Snapshot(
      db == null ? "UNKNOWN" : db.getStatus().getCode(),
      ManagementFactory.getRuntimeMXBean().getUptime() / 1000,
      cpu == null ? null : cpu * 100,
      heap.getUsed(), heap.getMax(),
      connections("active"), connections("max"),
      count, client, server, count == 0 ? null : elapsed / count
    ));
  }

  private Double gauge(String name) {
    Gauge meter = registry.find(name).gauge();
    double value = meter == null ? Double.NaN : meter.value();
    return Double.isFinite(value) && value >= 0 ? value : null;
  }

  private Integer connections(String type) {
    Double value = gauge("hikaricp.connections." + type);
    return value == null ? null : value.intValue();
  }
}
