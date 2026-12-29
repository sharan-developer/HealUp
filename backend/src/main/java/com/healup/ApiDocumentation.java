package com.healup;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.*;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.*;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.stereotype.Component;

/** Describe concrete resources handled by the shared controller mappings. */
@Component
public class ApiDocumentation implements OpenApiCustomizer {
  private static final String AUTH = "Authentication";
  private static final String VISITS = "Appointments";
  private static final String ADMIN = "Administration";
  private static final String STAFF = "Schedules and leave";
  private static final String ACCOUNT = "Profile and notifications";
  private static final String CARE = "Clinical records";
  private static final String DIRECTORY = "Hospital directory";
  private static final String BILLING = "Payments";

  @Override
  public void customise(OpenAPI api) {
    api.getInfo().setDescription(api.getInfo().getDescription() + """


      **Start here** — Execute GET /api/auth/csrf, then POST /api/auth/login with your own account.
      Use **Try it out** and **Execute**. The browser handles cookies and the CSRF header.
      Check GET /api/dashboard to see your portal. Log out before switching users.

      This is the running hospital database. Writes change records and can trigger email.
      Use fictional data. Enter local appointment times without a UTC suffix.
      """);
    for (String name : List.of(AUTH, ACCOUNT, DIRECTORY, VISITS, STAFF, CARE, BILLING, ADMIN))
      api.addTagsItem(new Tag().name(name));
    api.getComponents().addSecuritySchemes("session", new SecurityScheme()
        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.COOKIE).name("session")
        .description("HttpOnly JWT set by login. Use the login endpoint in this browser."));
    var paths = api.getPaths();
    var ordered = new Paths();
    for (String action : List.of("csrf", "login", "register", "logout")) {
      String path = "/api/auth/" + action;
      ordered.addPathItem(path, paths.get(path));
    }
    ordered.putAll(paths);
    api.setPaths(ordered);
    paths = ordered;
    expand(paths, "/api/{kind}", "doctors departments treatments schedules appointments leaves payments prescriptions queue notifications analytics audit history me");
    expand(paths, "/api/admin/{kind}", "departments treatments");
    expand(paths, "/api/admin/{kind}/{id}", "departments treatments");
    paths.values().forEach(path -> path.readOperations().forEach(this::describe));
    var schemas = api.getComponents().getSchemas();
    schemas.get("Login").getProperties().put("portal", new StringSchema()
        ._enum(List.of("PATIENT","DOCTOR","SUPER_ADMIN")).example("PATIENT"));
    schemas.get("Booking").getProperties().put("method", new StringSchema()
        ._enum(List.of("HOSPITAL","ONLINE")).example("HOSPITAL"));
    paths.get("/api/auth/login").getPost().getRequestBody().getContent()
        .get("application/json").setExample(Map.of("email","patient@example.com",
        "password","replace-with-your-password","portal","PATIENT"));
  }

  private void expand(Paths paths, String template, String resources) {
    var route = paths.remove(template);
    route.readOperationsMap().forEach((method, source) -> {
      for (String name : resources.split(" ")) {
        var target = paths.computeIfAbsent(template.replace("{kind}",name), k -> new PathItem());
        var parameters = source.getParameters().stream().filter(p -> !"kind".equals(p.getName())).toList();
        target.operation(method, new Operation().operationId(source.getOperationId()+"_"+name)
            .parameters(new ArrayList<>(parameters)).requestBody(source.getRequestBody())
            .responses(source.getResponses()));
      }
    });
  }

  private void describe(Operation op) {
    String id = op.getOperationId();
    if (!Set.of("csrf","register","login").contains(id)) {
      op.addSecurityItem(new SecurityRequirement().addList("session"));
      op.getResponses().addApiResponse("401",new ApiResponse().description("Sign in or renew the session"));
    }
    op.getResponses().addApiResponse("403",new ApiResponse().description("Check permissions and CSRF cookie"));
    switch (id) {
      case "csrf" -> label(op, AUTH, "1. Get the CSRF cookie before making changes");
      case "login" -> {
        label(op,AUTH,"2. Sign in as a patient, doctor or super admin");
        op.getResponses().addApiResponse("401",new ApiResponse().description("Invalid credentials or portal"));
      }
      case "register" -> label(op, AUTH, "Register a patient and sign in");
      case "logout" -> label(op, AUTH, "Sign out and invalidate account sessions");
      case "dashboard" -> label(op, ACCOUNT, "Read the current role's dashboard");
      case "patient", "list_me" -> label(op, ACCOUNT, "View my account");
      case "profile" -> label(op, ACCOUNT, "Update name and phone");
      case "reminders" -> label(op, ACCOUNT, "Patient: enable or disable advance emails");
      case "seen" -> label(op, ACCOUNT, "Mark a notification read (0 for all)");
      case "list_notifications" -> label(op, ACCOUNT, "List my notifications");
      case "list_doctors", "list_departments", "list_treatments" ->
          label(op, DIRECTORY, "Browse " + id.substring(5));
      case "slots" -> label(op,VISITS,"Find slots by doctor user ID and date");
      case "book" -> label(op,VISITS,"Patient: book a visit and select payment method");
      case "list_appointments" -> label(op,VISITS,"Search authorized visits");
      case "list_history" -> label(op,VISITS,"Read appointment change history");
      case "list_queue" -> label(op,VISITS,"View queue tickets and waiting estimates");
      case "transition" -> {
        label(op,VISITS,"Patient cancellation or doctor queue action");
        actions(op,"CANCELLED","CHECKED_IN","IN_CONSULTATION","NO_SHOW");
      }
      case "move" -> {
        label(op,VISITS,"Admin proposal or patient rescheduling decision");
        actions(op,"propose","accept","reject","move");
      }
      case "suggestions" -> label(op,ADMIN,"Rank replacement slots by appointment ID");
      case "list_schedules" -> label(op,STAFF,"List weekly working hours");
      case "schedule" -> label(op,STAFF,"Doctor: replace weekly shifts and breaks");
      case "list_leaves" -> label(op,STAFF,"Review authorized leave requests");
      case "apply" -> label(op,STAFF,"Doctor: request leave");
      case "finish" -> label(op,CARE,"Doctor: complete a consultation and record medicines");
      case "list_prescriptions" -> label(op,CARE,"Patient or doctor: list consultation records");
      case "pay" -> label(op,BILLING,"Confirm simulated payment by appointment ID");
      case "list_payments" -> label(op,BILLING,"Patient or admin: view payment history");
      case "policy" -> label(op,ADMIN,"Update annual and consecutive leave limits");
      case "doctor" -> label(op,ADMIN,"Create or update a doctor account");
      case "decide" -> label(op,ADMIN,"Approve or reject leave with remarks");
      case "list_audit" -> label(op,ADMIN,"Search operational audit logs");
      case "monitoring" -> label(op,ADMIN,"View database health and runtime metrics");
      case "applicationLogs" -> label(op,ADMIN,"Read the latest 200 application logs");
      case "list_analytics" -> label(op,ADMIN,"Count registered patients");
      case "catalog_departments", "catalog_treatments" -> label(op,ADMIN,"Create or edit " + id.substring(8));
      case "remove_departments", "remove_treatments" -> label(op,ADMIN,"Remove unused " + id.substring(7));
    }
  }

  private void label(Operation op, String tag, String summary) {
    op.setTags(List.of(tag));
    op.setSummary(summary);
  }

  private void actions(Operation op, String... choices) {
    op.getParameters().stream().filter(p -> "action".equals(p.getName()))
        .forEach(p -> p.setSchema(new StringSchema()._enum(List.of(choices))));
  }
}
