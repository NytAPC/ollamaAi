package com.qwenchat.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

  @Value("${app.cors.allowed-origins:null}")
  private String[] allowedOrigins;

  @Value("${app.cors.allowed-origin-patterns:http://localhost,http://127.0.0.1,http://localhost:*,http://127.0.0.1:*,http://192.168.*:*,http://10.*:*,http://172.16.*:*,http://172.17.*:*,http://172.18.*:*,http://172.19.*:*,http://172.2*:*,http://172.30.*:*,http://172.31.*:*,chrome-extension://*,moz-extension://*,safari-web-extension://*}")
  private String[] allowedOriginPatterns;

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    applyCors(registry.addMapping("/api/**"));
    applyCors(registry.addMapping("/translate"));
    applyCors(registry.addMapping("/languages"));
    applyCors(registry.addMapping("/detect"));
  }

  private void applyCors(CorsRegistration registration) {
    registration.allowedOrigins(allowedOrigins)
        .allowedOriginPatterns(allowedOriginPatterns)
        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        .allowedHeaders("*")
        .exposedHeaders("*")
        .allowCredentials(false)
        .maxAge(3600);
  }
}