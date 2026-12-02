package com.studio.api.repository;

import com.studio.api.dto.AuthData.User;
import com.studio.api.security.Role;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.stream.Collectors;

@Repository
public class AccountRepository {
    public record Account(User user, String hash) {}

    private static final String SELECT = """
            SELECT u.*, (SELECT string_agg(role, ',' ORDER BY role) FROM studio_user_role WHERE user_id=u.id) roles
            FROM studio_user u
            """;
    private final JdbcTemplate db;

    public AccountRepository(JdbcTemplate db) { this.db = db; }

    private List<Account> query(String clause, Object... args) {
        return db.query(SELECT + clause, (rs, row) -> {
            String roles = rs.getString("roles");
            Set<Role> assigned = roles == null ? Set.of() :
                    Arrays.stream(roles.split(",")).map(Role::valueOf).collect(Collectors.toUnmodifiableSet());
            return new Account(new User(rs.getObject("id", UUID.class), rs.getString("email"),
                    rs.getString("display_name"), rs.getBoolean("active"), rs.getBoolean("must_change"), assigned),
                    rs.getString("password_hash"));
        }, args);
    }

    public Optional<Account> byEmail(String email) { return query("WHERE u.email = ?", email).stream().findFirst(); }
    public Optional<Account> byId(UUID id, boolean lock) {
        if (lock) db.queryForList("SELECT id FROM studio_user WHERE id = ? FOR UPDATE", id);
        return query("WHERE u.id = ?", id).stream().findFirst();
    }
    public List<User> page(int limit, long offset) {
        return query("ORDER BY u.email, u.id LIMIT ? OFFSET ?", limit, offset).stream().map(Account::user).toList();
    }
    public long count() { return db.queryForObject("SELECT count(*) FROM studio_user", Long.class); }

    public void insert(UUID id, String email, String name, String hash, boolean active, Set<Role> roles) {
        db.update("INSERT INTO studio_user(id,email,display_name,password_hash,active) VALUES (?,?,?,?,?)",
                id, email, name, hash, active);
        setRoles(id, roles);
    }
    public void update(UUID id, String email, String name, boolean active, Set<Role> roles) {
        db.update("UPDATE studio_user SET email=?,display_name=?,active=? WHERE id=?", email, name, active, id);
        setRoles(id, roles);
    }
    private void setRoles(UUID id, Set<Role> roles) {
        db.update("DELETE FROM studio_user_role WHERE user_id=?", id);
        for (Role role : roles) db.update("INSERT INTO studio_user_role VALUES (?,?)", id, role.name());
    }
    public void password(UUID id, String hash, boolean temporary) {
        db.update("UPDATE studio_user SET password_hash=?,must_change=? WHERE id=?", hash, temporary, id);
    }
}
