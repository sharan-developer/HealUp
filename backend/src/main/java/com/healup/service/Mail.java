package com.healup.service;

import com.healup.Brand;
import com.healup.repository.Accounts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.*;
import org.springframework.transaction.event.TransactionalEventListener;

@EnableAsync
@org.springframework.stereotype.Component
public class Mail {

  public record Alert(long id) {}

  // Demo accounts retain portal notifications but must never reach public SMTP.
  static boolean canEmail(String recipient) {
    if (recipient == null) return false;
    int at = recipient.lastIndexOf('@');
    if (at < 1) return false;
    String domain = recipient.substring(at + 1).strip().toLowerCase(java.util.Locale.ROOT);
    if (domain.endsWith(".")) domain = domain.substring(0, domain.length() - 1);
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
    if (host.isBlank() || from.isBlank()) return;
    try {
      String recipient = accounts.findById(event.id()).orElseThrow().email;
      if (!canEmail(recipient)) return;
      var message = new SimpleMailMessage();
      message.setFrom(from);
      message.setTo(recipient);
      message.setSubject(brand.name() + " portal update");
      message.setText("Sign in to view your latest notification.\n\n" + brand.hospital() + "\n" + brand.contact());
      sender.send(message);
    } catch (RuntimeException ignored) {
      System.err.println("Optional email delivery failed");
    }
  }
}
