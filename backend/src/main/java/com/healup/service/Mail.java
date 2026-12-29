package com.healup.service;

import com.healup.Brand;
import com.healup.repository.Accounts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.*;
import org.springframework.transaction.event.TransactionalEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EnableAsync
@org.springframework.stereotype.Component
public class Mail {

  private static final Logger logger =
      LoggerFactory.getLogger(Mail.class);

  public record Alert(long id) {}

  // Prevent emails from being sent to demo accounts.
  static boolean canEmail(String recipient) {
    if (recipient == null) return false;

    int at = recipient.lastIndexOf('@');

    if (at < 1) return false;

    String domain = recipient.substring(at + 1)
        .strip()
        .toLowerCase(java.util.Locale.ROOT);

    if (domain.endsWith(".")) {
      domain = domain.substring(0, domain.length() - 1);
    }

    return domain.contains(".") && !domain.endsWith(".test");
  }

  final Accounts accounts;
  final JavaMailSender sender;
  final Brand brand;

  public Mail(Accounts accounts, JavaMailSender sender, Brand brand) {
    this.brand = brand;
    this.accounts = accounts;
    this.sender = sender;
  }

  @Value("${spring.mail.host}")
  String host;

  @Value("${spring.mail.username}")
  String from;

  @Async
  @TransactionalEventListener
  public void send(Alert event) {

    logger.debug("Processing email notification");

    if (host.isBlank() || from.isBlank()) {
      logger.warn("Email notification skipped due to missing SMTP configuration");
      return;
    }

    try {
      String recipient =
          accounts.findById(event.id()).orElseThrow().email;

      if (!canEmail(recipient)) {
        logger.debug("Email skipped for demo or invalid recipient");
        return;
      }

      var message = new SimpleMailMessage();

      message.setFrom(from);
      message.setTo(recipient);
      message.setSubject(brand.name() + " portal update");

      message.setText(
          "Sign in to view your latest notification.\n\n"
          + brand.hospital() + "\n"
          + brand.contact()
      );

      sender.send(message);

      logger.info("Portal notification email submitted successfully");

    } catch (RuntimeException e) {

      logger.error("Email notification failed. Exception type: {}",
          e.getClass().getSimpleName());
    }
  }
}