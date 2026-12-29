package com.healup.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.healup.entity.Account;
import com.healup.repository.Accounts;
import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.*;
import org.springframework.security.web.csrf.*;

@Configuration
public class Access {

  private final NimbusJwtEncoder encoder;
  private final JwtDecoder decoder;

  @Value("${COOKIE_SECURE:true}")
  boolean secure;

  public Access(@Value("${JWT_SECRET}") String secret) {
    if (secret.length() < 32) throw new IllegalArgumentException(
      "Set JWT_SECRET to at least 32 random characters"
    );
    var key = new SecretKeySpec(
      secret.getBytes(java.nio.charset.StandardCharsets.UTF_8),
      "HmacSHA256"
    );
    encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    decoder = NimbusJwtDecoder.withSecretKey(key).build();
  }

  @Bean
  BCryptPasswordEncoder passwords() {
    return new BCryptPasswordEncoder();
  }

  public void cookie(HttpServletResponse response, Account user) {
    String token = "";
    if (user != null) {
      var claims = JwtClaimsSet.builder()
        .subject(user.id.toString())
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(7200))
        .claim("revision", user.revision)
        .build();
      token = encoder
        .encode(
          JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(),
            claims
          )
        )
        .getTokenValue();
    }
    response.addHeader(
      "Set-Cookie",
      org.springframework.http.ResponseCookie.from("session", token)
        .httpOnly(true)
        .secure(secure)
        .sameSite("Strict")
        .path("/")
        .maxAge(user == null ? 0 : 7200)
        .build()
        .toString()
    );
  }

  @Bean
  SecurityFilterChain chain(
    HttpSecurity http,
    Accounts users
  ) throws Exception {
    var csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
    csrf.setCookieCustomizer(b ->
      b.secure(secure).sameSite("Strict").path("/")
    );
    return http
      .sessionManagement(s ->
        s.sessionCreationPolicy(
          org.springframework.security.config.http.SessionCreationPolicy.STATELESS
        )
      )
      .csrf(c ->
        c
          .csrfTokenRepository(csrf)
          .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
      )
      .exceptionHandling(e ->
        e.authenticationEntryPoint((r, s, x) -> s.setStatus(401))
      )
      .authorizeHttpRequests(a ->
        a
          .requestMatchers(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/csrf",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/error"
          )
          .permitAll()
          .requestMatchers("/api/admin/**", "/api/analytics/**", "/actuator/**")
          .hasRole("SUPER_ADMIN")
          .requestMatchers("/api/consultations/**")
          .hasRole("DOCTOR")
          .requestMatchers("/api/patients/**")
          .hasRole("PATIENT")
          .anyRequest()
          .authenticated()
      )
      .addFilterBefore(
        new org.springframework.web.filter.OncePerRequestFilter() {
          protected void doFilterInternal(
            HttpServletRequest r,
            HttpServletResponse s,
            jakarta.servlet.FilterChain next
          ) throws java.io.IOException, jakarta.servlet.ServletException {
            if (r.getCookies() != null) for (var c : r.getCookies())
              if (c.getName().equals("session")) try {
                var jwt = decoder.decode(c.getValue());
                var u = users
                  .findById(Long.valueOf(jwt.getSubject()))
                  .orElse(null);
                if (
                  u != null &&
                  u.active &&
                  String.valueOf(u.revision).equals(
                    jwt.getClaimAsString("revision")
                  )
                ) SecurityContextHolder.getContext().setAuthentication(
                  new UsernamePasswordAuthenticationToken(
                    u,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + u.role))
                  )
                );
              } catch (JwtException | IllegalArgumentException ignored) {}
            next.doFilter(r, s);
          }
        },
        org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class
      )
      .build();
  }
}
