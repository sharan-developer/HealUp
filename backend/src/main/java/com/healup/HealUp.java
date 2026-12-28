package com.healup;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
@org.springframework.boot.context.properties.EnableConfigurationProperties(Brand.class)
public class HealUp {

  @org.springframework.context.annotation.Bean
  io.swagger.v3.oas.models.OpenAPI api(Brand brand) {
    return new io.swagger.v3.oas.models.OpenAPI().info(
      new io.swagger.v3.oas.models.info.Info().title(brand.name() + " API")
        .description(brand.hospital() + " - " + brand.tagline())
        .contact(new io.swagger.v3.oas.models.info.Contact().email(brand.contact()))
        .version("1.0"));
  }

  public static void main(String[] args) {
    SpringApplication.run(HealUp.class, args);
  }
}
