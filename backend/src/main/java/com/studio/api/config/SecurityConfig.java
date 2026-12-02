package com.studio.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.studio.api.error.ApiErrors;
import com.studio.api.service.AuthService;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.util.*;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    PasswordEncoder passwords() { return new BCryptPasswordEncoder(); }

    @Bean
    SecretKey jwtKey(@Value("${app.jwt-secret}") String encoded) {
        byte[] bytes = Base64.getDecoder().decode(encoded);
        if (bytes.length < 32) throw new IllegalArgumentException("JWT_SECRET_BASE64 must encode at least 32 bytes");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey secret) { return new NimbusJwtEncoder(new ImmutableSecret<>(secret)); }

    @Bean
    JwtDecoder jwtDecoder(SecretKey secret, @Value("${app.jwt-issuer}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secret).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http, AuthService auth, ObjectMapper json) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(routes -> routes
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .requestMatchers("/api/auth/me", "/api/auth/password").authenticated()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/**").hasAnyRole("VIEWER", "EDITOR", "ADMIN")
                        .requestMatchers("/", "/index.html", "/app.css", "/app.js", "/ui.js", "/api.js", "/orders.js", "/admin.js",
                                "/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resource -> resource.jwt(config -> config.jwtAuthenticationConverter(token -> {
                    UUID userId;
                    UUID sessionId;
                    try {
                        userId = UUID.fromString(token.getSubject());
                        sessionId = UUID.fromString(token.getClaimAsString("sid"));
                    } catch (IllegalArgumentException | NullPointerException ex) {
                        throw new InvalidBearerTokenException("Invalid session");
                    }
                    var user = auth.fromAccess(userId, sessionId)
                            .orElseThrow(() -> new InvalidBearerTokenException("Inactive session"));
                    var authorities = user.mustChangePassword() ? List.<SimpleGrantedAuthority>of()
                            : user.roles().stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role.name())).toList();
                    return UsernamePasswordAuthenticationToken.authenticated(user, null, authorities);
                })).authenticationEntryPoint((req,res,ex) -> send(json,req,res,401,"Необходим вход в систему")))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((req,res,ex) -> send(json,req,res,401,"Необходим вход в систему"))
                        .accessDeniedHandler((req,res,ex) -> send(json,req,res,403,"Недостаточно прав или требуется сменить пароль")))
                .build();
    }

    private void send(ObjectMapper json, HttpServletRequest req, HttpServletResponse res, int code, String message)
            throws IOException {
        if (code == 401) res.setHeader("WWW-Authenticate", "Bearer");
        res.setStatus(code);
        res.setContentType("application/json");
        json.writeValue(res.getOutputStream(), ApiErrors.body(code, message, req));
    }

    @Bean
    OpenAPI documentation() {
        return new OpenAPI().info(new Info().title("Студия звукозаписи").version("1.0"))
                .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
