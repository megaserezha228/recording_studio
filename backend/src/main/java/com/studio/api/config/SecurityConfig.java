package com.studio.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studio.api.error.Errors;
import com.studio.api.security.JwtTokens;
import com.studio.api.service.AuthService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    PasswordEncoder passwords() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, JwtTokens jwt, AuthService auth, ObjectMapper mapper,
            @Value("${app.origins}") List<String> origins) throws Exception {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(origins);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "Authorization", "X-Correlation-ID"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        http.csrf(c -> c.disable()).cors(c -> c.configurationSource(source))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/", "/index.html", "/app.js", "/studio.css", "/actuator/health",
                                "/error", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
                        .permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs",
                                "/v3/api-docs/**")
                        .hasRole("ADMIN").requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers("/api/auth/password").authenticated()
                        .requestMatchers("/api/clients/**", "/api/orders/*/permanent").hasRole("ADMIN")
                        .requestMatchers("/api/**").hasAnyRole("EDITOR", "ADMIN").anyRequest().denyAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> error(res, mapper, 401, "Требуется вход"))
                        .accessDeniedHandler((req, res, ex) -> error(res, mapper, 403, "Доступ запрещён")));
        http.addFilterBefore(new OncePerRequestFilter() {
            @Override
            protected boolean shouldNotFilter(HttpServletRequest request) {
                return Set.of("/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
                        .contains(request.getRequestURI());
            }

            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res,
                    FilterChain chain) throws IOException, ServletException {
                String header = req.getHeader("Authorization");
                String uri = req.getRequestURI();
                boolean docs = uri.startsWith("/swagger-ui") || uri.startsWith("/v3/api-docs");
                if (docs && header == null && req.getCookies() != null) {
                    for (Cookie cookie : req.getCookies()) {
                        if (cookie.getName().equals("studio_docs"))
                            header = "Bearer " + cookie.getValue();
                    }
                }
                if (header != null && header.startsWith("Bearer ")) {
                    try {
                        var claims = jwt.read(header.substring(7));
                        var user = auth.find(UUID.fromString(claims.getSubject())).filter(u -> u.active()
                                && u.generation() == ((Number) claims.get("generation")).longValue());
                        if (user.isPresent()) {
                            var u = user.get();
                            var roles = List.of(new SimpleGrantedAuthority("ROLE_" + u.role()));
                            SecurityContextHolder.getContext().setAuthentication(
                                    new UsernamePasswordAuthenticationToken(u, null, roles));
                            if (u.temporary() && (docs || uri.startsWith("/api/"))
                                    && !Set.of("/api/auth/me", "/api/auth/password", "/api/auth/logout",
                                            "/api/auth/refresh").contains(req.getRequestURI())) {
                                error(res, mapper, 403, "Смените временный пароль");
                                return;
                            }
                        }
                    } catch (JwtException | IllegalArgumentException ex) {
                        error(res, mapper, 401, "Токен недействителен");
                        return;
                    }
                }
                chain.doFilter(req, res);
            }
        }, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
    private static void error(HttpServletResponse res, ObjectMapper mapper, int status, String message)
            throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        mapper.writeValue(res.getOutputStream(), Errors.body(status, message));
    }
}
