package com.studio.api.config;

import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.studio.api.security.Passwords;

@Component
@ConditionalOnProperty(name = "app.bootstrap-enabled", matchIfMissing = true, havingValue = "true")
public record Bootstrap(JdbcClient db, PasswordEncoder encoder, @Value("${app.admin-email}") String email,
        @Value("${app.admin-password}") String password) implements ApplicationRunner {
    public void run(ApplicationArguments args) {
        if (db.sql("select count(*) from accounts").query(Long.class).single() > 0)
            return;
        Passwords.check(password);
        db.sql("""
                insert into accounts(id,name,email,role,password_hash) values(?,'Администратор',?,'ADMIN',?)
                on conflict(email) do nothing
                """).params(UUID.randomUUID(), email.toLowerCase(Locale.ROOT), encoder.encode(password))
                .update();
    }
}
