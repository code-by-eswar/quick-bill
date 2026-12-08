package com.quickbill.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Date;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter
        extends OncePerRequestFilter {
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log =
            LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            FilterChain filterChain) throws ServletException, IOException {

            throws ServletException, IOException {

        log.info("JWT filter executed for request: {}",
                request.getRequestURI());

        // read authorization header
        String authHeader = request.getHeader("Authorization");

        log.info("Authorization Header: {}", authHeader);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        // check bearer token existence
        if (authHeader == null
                || !authHeader.startsWith("Bearer ")) {

            log.warn("JWT token missing or invalid format");

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        // extract token
        String token = authHeader.substring(7);

        log.info("JWT token extracted successfully");

        try {
            Claims claims = jwtService.extractAllClaims(token);
            String email = claims.getSubject();
            String role = claims.get("role", String.class);
            Date expiration = claims.getExpiration();

            // extract email from token
            String email = jwtService.extractUsername(token);
            if (email != null
                    && role != null
                    && !role.isBlank()
                    && expiration != null
                    && expiration.after(new Date())
                    && SecurityContextHolder.getContext().getAuthentication() == null) {

            log.info("JWT belongs to user: {}", email);

            // validate token
            boolean isValid = jwtService.validateToken(token, email);

            if (isValid) {

                log.info("JWT token validated successfully");

                // extract role from token
                String role = jwtService
                        .extractAllClaims(token)
                        .get("role", String.class);

                log.info("User role extracted from token: {}", role);

                // create authentication object
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                email,
                                null,
                                List.of(
                                        new SimpleGrantedAuthority(
                                                "ROLE_" + role
                                        )
                                )
                                List.of(new SimpleGrantedAuthority("ROLE_" + role))
                        );
                authentication.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request));

                // set authentication in security context
                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);

                log.info("Security context updated for user: {}",
                        email);

            } else {

                log.warn("JWT token validation failed");
                SecurityContextHolder.getContext().setAuthentication(authentication);
                log.debug("Authenticated request for user: {}", email);
            }

        } catch (Exception ex) {

            log.error("JWT processing failed: {}",
                    ex.getMessage());
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
            log.warn("JWT validation failed for URI {}: {}",
                    request.getRequestURI(), ex.getMessage());
        }

        // continue request flow
        filterChain.doFilter(request, response);
    }
}