package com.healup.service;

import com.healup.Brand;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.*;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class AppointmentEmail {

  private final Brand brand;
  private final JavaMailSender sender;
  private final String address, link, from, template;
  private final boolean enabled;
  private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern(
    "EEEE, d MMMM uuuu 'at' h:mm a 'IST'",
    Locale.ENGLISH
  ).withZone(ZoneId.of("Asia/Kolkata"));

  public AppointmentEmail(
    Brand brand,
    JavaMailSender sender,
    @Value("${reminders.address}") String address,
    @Value("${reminders.portal}") String portal,
    @Value("${spring.mail.host}") String host,
    @Value("${spring.mail.username}") String from,
    @Value("${spring.mail.password}") String password,
    @Value("${spring.mail.properties.mail.smtp.auth}") boolean auth
  ) throws java.io.IOException {
    this.brand = brand;
    this.sender = sender;
    this.address = address.isBlank()
      ? "Contact the hospital desk for directions"
      : address;
    this.link = portal.replaceAll("/+$", "") + "/patient/appointments";
    this.from = from;
    enabled =
      !host.isBlank() && !from.isBlank() && (!auth || !password.isBlank());
    template = new ClassPathResource(
      "mail/appointment.html"
    ).getContentAsString(StandardCharsets.UTF_8);
  }

  boolean configured() {
    return enabled;
  }

  void send(
    String type,
    String patient,
    String recipient,
    ZonedDateTime start
  ) throws Exception {
    String title = switch (type) {
      case "CONFIRMATION" -> "Your appointment is booked";
      case "CANCELLATION" -> "Appointment cancelled";
      case "RESCHEDULED" -> "Appointment rescheduled";
      default -> "Upcoming appointment";
    };
    String details = type.equals("CANCELLATION")
      ? "This visit has been cancelled. You do not need to attend. Sign in to arrange another time."
      : "Please arrive 15 minutes early and check in at reception with your ID. If you cannot attend, sign in to change your booking.";
    String date = DISPLAY.format(start);
    String plain = String.join(
      "\n",
      brand.name(),
      title,
      "Hello " + patient + ",",
      date,
      brand.hospital(),
      address,
      details,
      link
    );
    String html = template.formatted(
      escape(brand.name()),
      escape(brand.tagline()),
      title,
      escape(patient),
      date,
      escape(brand.hospital()),
      escape(address),
      details,
      escape(link)
    );
    var message = sender.createMimeMessage();
    var helper = new MimeMessageHelper(message, true, "UTF-8");
    helper.setFrom(from, brand.name());
    helper.setTo(recipient);
    helper.setSubject(brand.name() + " | " + title);
    helper.setText(plain, html);
    sender.send(message);
  }

  private static String escape(String value) {
    return HtmlUtils.htmlEscape(value);
  }
}
