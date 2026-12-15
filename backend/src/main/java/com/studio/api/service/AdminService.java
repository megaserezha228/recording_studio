package com.studio.api.service;

import java.util.*;
import com.studio.api.dto.Accounts.*;
import com.studio.api.security.*;
import com.studio.api.error.Problem;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AdminService {
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final AuthService auth;
    private final AuditService audit;

    public AdminService(JdbcClient db, PasswordEncoder encoder, AuthService auth, AuditService audit) {
        this.db = db;
        this.encoder = encoder;
        this.auth = auth;
        this.audit = audit;
    }
    private long offset(int page, int size) {
        if (page < 0 || size < 1 || size > 100)
            throw Problem.bad("Проверьте номер и размер страницы");
        return (long) page * size;
    }
    public Map<String, Object> users(int page, int size) {
        var rows = db.sql("select " + AuthService.PROFILE + " from accounts order by email limit ? offset ?")
                .params(size, offset(page, size)).query(Profile.class).list();
        return Map.of("content", rows, "totalElements",
                db.sql("select count(*) from accounts").query(Long.class).single());
    }
    public UUID save(UUID id, Edit input) {
        String email = input.email().toLowerCase(Locale.ROOT);
        if (id == null) {
            Passwords.check(input.temporaryPassword());
            id = UUID.randomUUID();
            db.sql("insert into accounts(id,name,email,role,active,password_hash) values(?,?,?,?,?,?)")
                    .params(id, input.name(), email, input.role().name(), input.active(),
                            encoder.encode(input.temporaryPassword()))
                    .update();
        } else {
            if (id.equals(Current.user().id()) && (!input.active() || input.role() != Current.user().role()))
                throw Problem.bad("Сохраните доступ текущего администратора");
            if (db.sql(
                    "update accounts set name=?,email=?,role=?,active=?,generation=generation+1 where id=?")
                    .params(input.name(), email, input.role().name(), input.active(), id).update() == 0)
                throw Problem.missing();
            db.sql("delete from refresh_sessions where account_id=?").param(id).update();
        }
        audit.log("SAVE_ACCOUNT", "ACCOUNT", id, email);
        return id;
    }
    public void reset(UUID id, Reset input) {
        auth.setPassword(id, input.temporaryPassword(), true);
        audit.log("RESET_PASSWORD", "ACCOUNT", id, "Выдан временный пароль");
    }
    public Map<String, Object> events(String q, int page, int size, String sort, String direction) {
        String order = switch (sort) {
            case "time" -> "occurred_at";
            case "actor" -> "actor";
            case "event" -> "event";
            default -> throw Problem.bad("Неизвестное поле сортировки");
        };
        String dir = switch (direction.toLowerCase(Locale.ROOT)) {
            case "asc" -> " asc";
            case "desc" -> " desc";
            default -> throw Problem.bad("Неизвестное направление сортировки");
        };
        String filter = " from audit_events where strpos(lower(concat_ws(' ',actor,event,entity,entity_id,description,correlation_id)),lower(?))>0";
        var rows = db.sql("select *" + filter + " order by " + order + dir + ",id limit ? offset ?")
                .params(q, size, offset(page, size)).query().listOfRows();
        return Map.of("content", rows, "totalElements",
                db.sql("select count(*)" + filter).param(q).query(Long.class).single());
    }
}
