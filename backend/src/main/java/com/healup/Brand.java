package com.healup;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("brand")
public record Brand(String name, String hospital, String tagline, String contact) {}
