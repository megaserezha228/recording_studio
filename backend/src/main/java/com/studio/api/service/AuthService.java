package com.studio.api.service;

import com.studio.api.dto.AuthData.*;
import com.studio.api.dto.PageResult;
import com.studio.api.error.ApiError;
import com.studio.api.filter.PageRequestFactory;
import com.studio.api.repository.AccountRepository;
import com.studio.api.security.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;

@Service
public class AuthService {
    private record Session(UUID id, UUID userId) {}
    private final AccountRepository accounts;
    private final JdbcTemplate db;
    private final JwtEncoder jwt;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final LoginLimiter limiter;
    private final String issuer;
    private final long accessSeconds;
    private final long refreshDays;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public AuthService(AccountRepository accounts, JdbcTemplate db, JwtEncoder jwt, PasswordEncoder passwords,
                       AuditService audit, LoginLimiter limiter, @Value("${app.jwt-issuer}") String issuer,
                       @Value("${app.access-minutes}") long accessMinutes, @Value("${app.refresh-days}") long refreshDays) {
        if (accessMinutes < 1 || accessMinutes > 30 || refreshDays < 1 || refreshDays > 30) {
            throw new IllegalArgumentException("Invalid access or refresh lifetime");
        }
        this.accounts = accounts;
        this.db = db;
        this.jwt = jwt;
        this.passwords = passwords;
        this.audit = audit;
        this.limiter = limiter;
        this.issuer = issuer;
        this.accessSeconds = accessMinutes * 60;
        this.refreshDays = refreshDays;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Bean
    static ApplicationRunner bootstrap(AuthService auth, @Value("${app.admin-email}") String email,
                                       @Value("${app.admin-name}") String name,
                                       @Value("${app.admin-password}") String password) {
        return args -> auth.bootstrapAdmin(email, name, password);
    }

    @Transactional
    public void bootstrapAdmin(String email, String name, String password) {
        if (accounts.count() == 0) {
            PasswordPolicy.requireStrong(password);
            accounts.insert(UUID.randomUUID(), normalize(email), name.strip(), passwords.encode(password), true, Set.of(Role.ADMIN));
        }
    }

    @Transactional
    public Tokens login(Login input, String address) {
        String email = normalize(input.email());
        limiter.attempt(address, email);
        var candidate = accounts.byEmail(email).flatMap(found -> accounts.byId(found.user().id(), true));
        boolean valid = matches(input.password(), candidate.map(AccountRepository.Account::hash).orElse(dummyHash));
        if (!valid || candidate.isEmpty() || !candidate.get().user().active() || !candidate.get().user().email().equals(email)) {
            throw ApiError.unauthorized();
        }
        User user = candidate.get().user();
        limiter.success(email);
        db.update("DELETE FROM refresh_session WHERE user_id=? AND expires_at <= now()", user.id());
        Tokens tokens = newSession(user);
        audit.record(user.id(), "LOGIN", "USER", user.id(), "Вход в систему");
        return tokens;
    }

    @Transactional
    public Tokens refresh(String token) {
        String hash = digest(token);
        Session session = db.query("SELECT id,user_id FROM refresh_session WHERE token_hash=? AND expires_at > now()",
                (rs,row) -> new Session(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)), hash)
                .stream().findFirst().orElseThrow(ApiError::unauthorized);
        User user = accounts.byId(session.userId(), true).map(AccountRepository.Account::user)
                .filter(User::active).orElseThrow(ApiError::unauthorized);
        String next = randomToken();
        int updated = db.update("UPDATE refresh_session SET token_hash=? WHERE id=? AND token_hash=? AND expires_at > now()",
                digest(next), session.id(), hash);
        if (updated != 1) throw ApiError.unauthorized();
        return tokens(user, session.id(), next);
    }

    @Transactional
    public void logout(String token) {
        db.update("DELETE FROM refresh_session WHERE token_hash=?", digest(token));
    }

    public Optional<User> fromAccess(UUID userId, UUID sessionId) {
        boolean exists = Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM refresh_session WHERE id=? AND user_id=? AND expires_at > now())
                """, Boolean.class, sessionId, userId));
        if (!exists) return Optional.empty();
        return accounts.byId(userId, false).map(AccountRepository.Account::user).filter(User::active);
    }

    @Transactional
    public Tokens change(User user, PasswordChange input) {
        var account = accounts.byId(user.id(), true).orElseThrow(ApiError::unauthorized);
        if (!account.user().active()) throw ApiError.unauthorized();
        if (!matches(input.currentPassword(), account.hash())) throw ApiError.bad("Текущий пароль неверен");
        PasswordPolicy.requireStrong(input.newPassword());
        if (matches(input.newPassword(), account.hash())) throw ApiError.bad("Новый пароль должен отличаться от текущего");
        accounts.password(user.id(), passwords.encode(input.newPassword()), false);
        revoke(user.id());
        audit.record("PASSWORD_CHANGE", "USER", user.id(), "Пароль изменён");
        return newSession(accounts.byId(user.id(), false).orElseThrow().user());
    }

    public PageResult<User> page(int page, int size) {
        var request = PageRequestFactory.of(page, size, "email", "asc", Map.of("email", "email"));
        return PageResult.of(accounts.page(size, request.getOffset()), page, size, accounts.count());
    }

    @Transactional
    public User create(UserCreate input) {
        PasswordPolicy.requireStrong(input.temporaryPassword());
        UUID id = UUID.randomUUID();
        UserInput user = input.user();
        accounts.insert(id, normalize(user.email()), user.name().strip(), passwords.encode(input.temporaryPassword()),
                user.active(), user.roles());
        audit.record("USER_CREATE", "USER", id, "Создана учётная запись");
        return accounts.byId(id, false).orElseThrow().user();
    }

    @Transactional
    public User update(User actor, UUID id, UserInput input) {
        accounts.byId(id, true).orElseThrow(() -> ApiError.missing("Пользователь не найден"));
        if (actor.id().equals(id) && (!input.active() || !input.roles().contains(Role.ADMIN))) {
            throw ApiError.bad("Администратор не может отключить себя или снять с себя роль администратора");
        }
        accounts.update(id, normalize(input.email()), input.name().strip(), input.active(), input.roles());
        if (!input.active()) revoke(id);
        audit.record("USER_UPDATE", "USER", id, "Изменена учётная запись");
        return accounts.byId(id, false).orElseThrow().user();
    }

    @Transactional
    public void reset(UUID id, String temporary) {
        accounts.byId(id, true).orElseThrow(() -> ApiError.missing("Пользователь не найден"));
        PasswordPolicy.requireStrong(temporary);
        accounts.password(id, passwords.encode(temporary), true);
        revoke(id);
        audit.record("PASSWORD_RESET", "USER", id, "Установлен временный пароль");
    }

    private boolean matches(String raw, String hash) {
        return raw.getBytes(StandardCharsets.UTF_8).length <= 72 && passwords.matches(raw, hash);
    }
    private void revoke(UUID id) { db.update("DELETE FROM refresh_session WHERE user_id=?", id); }
    private static String normalize(String email) { return email.strip().toLowerCase(Locale.ROOT); }

    private Tokens newSession(User user) {
        UUID id = UUID.randomUUID();
        String refresh = randomToken();
        db.update("INSERT INTO refresh_session VALUES (?,?,?,?)", id, digest(refresh), user.id(),
                Timestamp.from(Instant.now().plus(Duration.ofDays(refreshDays))));
        return tokens(user, id, refresh);
    }

    private Tokens tokens(User user, UUID sessionId, String refresh) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject(user.id().toString()).issuedAt(now)
                .expiresAt(now.plusSeconds(accessSeconds)).claim("sid", sessionId.toString()).build();
        String bearer = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Tokens(bearer, refresh, accessSeconds, user);
    }

    private String randomToken() {
        byte[] value = new byte[32];
        random.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
