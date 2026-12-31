package com.youcode.covoiturage.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import lombok.RequiredArgsConstructor;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

  private final BearerTokenFilter bearerTokenFilter;
  private final SecurityErrorResponseWriter errorResponseWriter;

  @Bean
  FilterRegistrationBean<BearerTokenFilter> bearerFilterRegistration() {
    FilterRegistrationBean<BearerTokenFilter> registration = new FilterRegistrationBean<>(bearerTokenFilter);
    registration.setEnabled(false);
    return registration;
  }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http
        .authorizeHttpRequests(requests -> requests
            .requestMatchers(HttpMethod.POST, "/api/auth/register/driver", "/api/auth/register/passenger",
                "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
            .permitAll()
            .requestMatchers(HttpMethod.GET, "/api/trajets").permitAll()
            .requestMatchers("/api/drivers/*/vehicles", "/api/drivers/*/vehicles/**").hasRole("DRIVER")
            .requestMatchers(HttpMethod.POST, "/api/trips").hasRole("DRIVER")
            .requestMatchers(HttpMethod.PATCH, "/api/trips/*/cancel", "/api/trips/*/complete").hasRole("DRIVER")
            .requestMatchers(HttpMethod.POST, "/api/reservations").hasRole("PASSENGER")
            .requestMatchers(HttpMethod.PATCH, "/api/reservations/*/cancel").hasRole("PASSENGER")
            .requestMatchers("/api/payments", "/api/payments/**").hasRole("PASSENGER")
            .requestMatchers(HttpMethod.PUT, "/api/trips/*", "/api/reservations/*").denyAll()
            .requestMatchers(HttpMethod.DELETE, "/api/trips/*", "/api/reservations/*").denyAll()
            .anyRequest().authenticated())
        .exceptionHandling(exceptions -> exceptions
            .authenticationEntryPoint(
                (request, response, exception) -> errorResponseWriter.write(HttpStatus.UNAUTHORIZED, request, response))
            .accessDeniedHandler(
                (request, response, exception) -> errorResponseWriter.write(HttpStatus.FORBIDDEN, request, response)))
        .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .csrf(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .addFilterBefore(bearerTokenFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
    return configuration.getAuthenticationManager();
  }
}
