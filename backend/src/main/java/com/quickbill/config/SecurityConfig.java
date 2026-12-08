package com.quickbill.config;

import com.quickbill.security.jwt.JwtAuthenticationFilter;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http

                // disable csrf
                .csrf(csrf -> csrf.disable())

                // stateless session
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                // authorization rules
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth

                        // public endpoints
                        .requestMatchers("/api/auth/**").permitAll()

                        // admin only - user management
                        .requestMatchers("/api/users/**").hasRole("ADMIN")

                        // admin only - category write operations
                        .requestMatchers(HttpMethod.POST, "/api/categories/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/categories/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/categories/**").hasRole("ADMIN")

                        // admin only - product write operations
                        .requestMatchers(HttpMethod.POST, "/api/products/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/products/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/products/**").hasRole("ADMIN")

                        // all other APIs (GET categories, GET products, etc.) require login
                        .requestMatchers(HttpMethod.GET, "/api/bills/summary").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/bills/*/cancel").hasRole("ADMIN")
                        .requestMatchers("/api/bills/**").hasAnyRole("ADMIN", "CASHIER")

                        .anyRequest().authenticated()
                )

                // add jwt filter before spring auth filter
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}