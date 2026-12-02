package com.studio.api.service;

import com.studio.api.dto.PageResult;
import com.studio.api.dto.AuthData.User;
import com.studio.api.filter.PageRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.*;

import java.time.OffsetDateTime;
import java.util.*;

@Service
public class AuditService {
    public record Event(UUID id, UUID userId, String user, String type, String entityType, UUID entityId,
                        String description, String correlationId, OffsetDateTime occurredAt) {}
    private final JdbcTemplate db;

    public AuditService(JdbcTemplate db) { this.db = db; }

    public void record(String type, String entity, UUID id, String description) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        UUID actor = authentication != null && authentication.getPrincipal() instanceof User user ? user.id() : null;
        record(actor, type, entity, id, description);
    }

    public void record(UUID actor, String type, String entity, UUID id, String description) {
        var attributes = RequestContextHolder.getRequestAttributes();
        Object requestId = attributes == null ? null : attributes.getAttribute("correlationId", RequestAttributes.SCOPE_REQUEST);
        db.update("INSERT INTO audit_event(id,actor_id,event_type,entity_type,entity_id,description,correlation_id) VALUES (?,?,?,?,?,?,?)",
                UUID.randomUUID(), actor, type, entity, id, description,
                requestId == null ? UUID.randomUUID().toString() : requestId.toString());
    }

    public PageResult<Event> search(String q, int page, int size, String sort, String direction) {
        var request = PageRequestFactory.of(page, size, sort, direction,
                Map.of("occurredAt", "occurred_at", "type", "event_type", "user", "u.email"));
        String from = """
                FROM audit_event a LEFT JOIN studio_user u ON u.id = a.actor_id
                WHERE strpos(lower(concat_ws(' ',u.email,a.event_type,a.entity_type,a.description,a.correlation_id,a.entity_id)), ?) > 0
                """;
        String term = q.strip().toLowerCase(Locale.ROOT);
        var column = request.getSort().iterator().next();
        String order = column.getProperty() + " " + column.getDirection().name();
        long total = db.queryForObject("SELECT count(*) " + from, Long.class, term);
        var events = db.query("SELECT a.*, u.email " + from + " ORDER BY " + order + ", a.id LIMIT ? OFFSET ?",
                (rs, row) -> new Event(rs.getObject("id", UUID.class), rs.getObject("actor_id", UUID.class),
                        rs.getString("email"), rs.getString("event_type"), rs.getString("entity_type"),
                        rs.getObject("entity_id", UUID.class), rs.getString("description"), rs.getString("correlation_id"),
                        rs.getObject("occurred_at", OffsetDateTime.class)), term, size, request.getOffset());
        return PageResult.of(events, page, size, total);
    }
}
