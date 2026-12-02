package com.studio.api.service;

import com.studio.api.dto.AuthData.User;
import com.studio.api.dto.OrderData.*;
import com.studio.api.error.ApiError;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class NoteService {
    private final JdbcTemplate db;
    private final OrderService orders;
    private final AuditService audit;

    public NoteService(JdbcTemplate db, OrderService orders, AuditService audit) {
        this.db = db;
        this.orders = orders;
        this.audit = audit;
    }

    @Transactional(readOnly=true)
    public List<Note> list(UUID order) {
        orders.require(order);
        return read("WHERE n.order_uuid=? ORDER BY n.pinned DESC,n.created_at DESC,n.id", order);
    }

    @Transactional
    public Note save(UUID order, UUID id, User author, NoteInput input) {
        orders.require(order);
        UUID key = id == null ? UUID.randomUUID() : id;
        if (id == null) {
            db.update("INSERT INTO order_note(id,order_uuid,author_id,body,pinned) VALUES(?,?,?,?,?)",
                    key, order, author.id(), input.body(), input.pinned());
        } else {
            int updated = db.update("UPDATE order_note SET body=?,pinned=?,updated_at=now() WHERE id=? AND order_uuid=?",
                    input.body(), input.pinned(), id, order);
            if (updated == 0) throw ApiError.missing("Заметка не найдена");
        }
        audit.record(id == null ? "NOTE_CREATE" : "NOTE_UPDATE", "NOTE", key, "Заметка к заказу " + order);
        return read("WHERE n.id=?", key).getFirst();
    }

    @Transactional
    public void delete(UUID order, UUID id) {
        if (db.update("DELETE FROM order_note WHERE id=? AND order_uuid=?", id, order) == 0) {
            throw ApiError.missing("Заметка не найдена");
        }
        audit.record("NOTE_DELETE", "NOTE", id, "Заметка к заказу " + order);
    }

    private List<Note> read(String where, Object value) {
        return db.query("""
                SELECT n.*,u.display_name FROM order_note n JOIN studio_user u ON n.author_id=u.id
                """ + where, (rs,row) -> new Note(rs.getObject("id", UUID.class), rs.getObject("author_id", UUID.class),
                rs.getString("display_name"), rs.getString("body"), rs.getBoolean("pinned"),
                rs.getObject("created_at", OffsetDateTime.class), rs.getObject("updated_at", OffsetDateTime.class)), value);
    }
}
