package com.studio.api.service;

import java.util.*;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import com.studio.api.security.Current;

@Service
public class AuditService {
    private final JdbcClient db;
    public AuditService(JdbcClient db) {
        this.db = db;
    }

    public void log(String event, String entity, UUID id, String description) {
        write(Current.user().email(), event, entity, id, description);
    }
    public void write(String actor, String event, String entity, UUID id, String description) {
        UUID correlation = UUID.fromString(
                Optional.ofNullable(MDC.get("correlationId")).orElseGet(() -> UUID.randomUUID().toString()));
        db.sql("""
                insert into audit_events(id,actor,event,entity,entity_id,description,correlation_id)
                values(?,?,?,?,?,?,?)
                """)
                .params(Arrays.asList(UUID.randomUUID(), actor, event, entity, id, description, correlation))
                .update();
    }
}
