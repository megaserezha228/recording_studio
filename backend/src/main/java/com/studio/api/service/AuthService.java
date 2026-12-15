package com.studio.api.service;

import com.studio.api.dto.Accounts.*;
import com.studio.api.error.Problem;
import com.studio.api.security.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    public static final String PROFILE = "id,name,email,role,active,temporary,generation";
    private final JdbcClient db;
    private final PasswordEncoder passwords;
    private final JwtTokens jwt;
    private final AuditService audit;
    private final int days;
    private final SecureRandom random = new SecureRandom();

    public AuthService(JdbcClient db, PasswordEncoder passwords, JwtTokens jwt, AuditService audit,
            @Value("${app.days}") int days) {
        this.db = db;
        this.passwords = passwords;
        this.jwt = jwt;
        this.audit = audit;
        this.days = days;
    }

    public Optional<Profile> find(UUID id) {
        return db.sql("select " + PROFILE + " from accounts where id=?").param(id).query(Profile.class)
                .optional();
    }
    private String digest(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
    private Session session(Profile user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        db.sql("insert into refresh_sessions values(?,?,now() + ? * interval '1 day')")
                .params(digest(token), user.id(), days).update();
        return new Session(jwt.issue(user), token, user);
    }

    @Transactional(noRollbackFor = Problem.class)
    public Session login(Login input) {
        String email = input.email().toLowerCase(Locale.ROOT);
        var row = db.sql("""
                select id,password_hash,active,coalesce(locked_until > now(),false) locked
                from accounts where email=? for update
                """).param(email).query().listOfRows().stream().findFirst();
        if (row.isEmpty()) {
            audit.write(email, "LOGIN_FAILED", "ACCOUNT", null, "Ошибка входа");
            throw Problem.unauthorized();
        }
        var account = row.get();
        UUID id = (UUID) account.get("id");
        if (!(boolean) account.get("active") || (boolean) account.get("locked"))
            throw Problem.unauthorized();
        if (!passwords.matches(input.password(), (String) account.get("password_hash"))) {
            db.sql("""
                    update accounts set failures=(failures+1)%5,
                    locked_until=case when failures>=4 then now()+interval '5 minutes' end where id=?
                    """).param(id).update();
            audit.write(email, "LOGIN_FAILED", "ACCOUNT", id, "Ошибка входа");
            throw Problem.unauthorized();
        }
        db.sql("update accounts set failures=0,locked_until=null where id=?").param(id).update();
        audit.write(email, "LOGIN", "ACCOUNT", id, "Вход");
        return session(find(id).orElseThrow());
    }
    @Transactional
    public Session refresh(Token input) {
        String hash = digest(input.refreshToken());
        UUID id = db.sql("""
                select a.id from accounts a join refresh_sessions s on a.id=s.account_id
                where s.digest=? and s.expires_at>now() and a.active for update of a
                """).param(hash).query(UUID.class).optional().orElseThrow(Problem::unauthorized);
        if (db.sql("delete from refresh_sessions where digest=?").param(hash).update() != 1)
            throw Problem.unauthorized();
        Profile user = find(id).orElseThrow(Problem::unauthorized);
        return session(user);
    }
    @Transactional
    public void logout(Token input) {
        db.sql("delete from refresh_sessions where digest=? returning account_id")
                .param(digest(input.refreshToken())).query(UUID.class).optional().flatMap(this::find)
                .ifPresent(user -> audit.write(user.email(), "LOGOUT", "ACCOUNT", user.id(), "Выход"));
    }
    @Transactional
    public void change(Password input) {
        UUID id = Current.user().id();
        String hash = db.sql("select password_hash from accounts where id=? for update").param(id)
                .query(String.class).single();
        if (!passwords.matches(input.currentPassword(), hash))
            throw Problem.unauthorized();
        if (passwords.matches(input.newPassword(), hash))
            throw Problem.bad("Выберите новый пароль");
        setPassword(id, input.newPassword(), false);
        audit.log("PASSWORD_CHANGED", "ACCOUNT", id, "Пароль изменён");
    }
    public void setPassword(UUID id, String password, boolean temporary) {
        Passwords.check(password);
        int count = db
                .sql("""
                        update accounts set password_hash=?,temporary=?,generation=generation+1,failures=0,locked_until=null where id=?
                        """)
                .params(passwords.encode(password), temporary, id).update();
        if (count == 0)
            throw Problem.missing();
        db.sql("delete from refresh_sessions where account_id=?").param(id).update();
    }
}
