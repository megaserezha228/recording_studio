package com.studio.api.service;

import com.studio.api.dto.Orders.*;
import com.studio.api.error.Problem;
import com.studio.api.security.Current;
import com.studio.api.domain.StudioClient;
import com.studio.api.repository.StudioClientRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional
public class StudioService {
    private final JdbcClient db;
    private final AuditService audit;
    private final StudioClientRepository clients;
    public StudioService(JdbcClient db, AuditService audit, StudioClientRepository clients) {
        this.db = db;
        this.clients = clients;
        this.audit = audit;
    }
    public List<Map<String, Object>> clients() {
        return clients.findAllByOrderByFullNameAscIdAsc().stream().map(c -> Map.<String,Object>of(
                "id", c.id, "full_name", c.fullName, "email", c.email, "phone", c.phone,
                "role", c.role.name(), "active", c.active)).toList();
    }

    public int client(Integer id, Client input) {
        StudioClient client = id == null ? new StudioClient() : clients.findLockedById(id).orElseThrow(Problem::missing);
        if (id == null) client.uuid = UUID.randomUUID();
        client.fullName = input.fullName();
        client.email = input.email();
        client.phone = input.phone();
        client.role = input.role();
        client.active = input.active();
        clients.saveAndFlush(client);
        audit.log("SAVE_CLIENT", "CLIENT", client.uuid, "Клиент №" + client.id);
        return client.id;
    }
    public void deleteClient(int id) {
        StudioClient client = clients.findLockedById(id).orElseThrow(Problem::missing);
        boolean hasOrders = db.sql("select exists(select 1 from recording_orders where client_id=?)")
                .param(id).query(Boolean.class).single();
        if (hasOrders) throw Problem.conflict("У клиента есть заказы. Проверьте также архив.");
        client.active = false;
        client.deleted = true;
        audit.log("DELETE_CLIENT", "CLIENT", client.uuid, "Удалён клиент №" + id);
    }

    private void checkOrder(UUID id) {
        if (db.sql("select id from recording_orders where uuid=?").param(id).query(Integer.class).optional()
                .isEmpty())
            throw Problem.missing();
    }
    public List<Map<String, Object>> notes(UUID order) {
        checkOrder(order);
        return db.sql("""
                select n.id,n.body,n.pinned,n.created_at,n.updated_at,a.name author from order_notes n
                join accounts a on a.id=n.author_id where order_uuid=? order by pinned desc,created_at desc
                """).param(order).query().listOfRows();
    }
    public UUID note(UUID order, UUID id, Note input) {
        checkOrder(order);
        if (id == null) {
            id = UUID.randomUUID();
            db.sql("insert into order_notes(id,order_uuid,author_id,body,pinned) values(?,?,?,?,?)")
                    .params(id, order, Current.user().id(), input.body(), input.pinned()).update();
        } else if (db
                .sql("update order_notes set body=?,pinned=?,updated_at=now() where id=? and order_uuid=?")
                .params(input.body(), input.pinned(), id, order).update() == 0)
            throw Problem.missing();
        audit.log("SAVE_NOTE", "NOTE", id, "Заказ " + order);
        return id;
    }
    public void removeNote(UUID order, UUID id) {
        if (db.sql("delete from order_notes where order_uuid=? and id=?").params(order, id).update() == 0)
            throw Problem.missing();
        audit.log("DELETE_NOTE", "NOTE", id, "Заказ " + order);
    }
    public Map<String, Object> summary() {
        var result = new LinkedHashMap<>(
                db.sql("""
                        select count(*) total,count(*) filter(where not archived) active,count(*) filter(where archived) archived,
                        count(*) filter(where paid) paid,coalesce(round(avg(hours),2),0) average_hours from recording_orders
                        """)
                        .query().singleRow());
        result.put("clients", db.sql("""
                select c.id,c.full_name label,count(o.id) count from clients c left join recording_orders o
                on o.client_id=c.id where not c.deleted group by c.id order by c.full_name
                """).query().listOfRows());
        result.put("statuses", db.sql(
                "select status label,count(*) count from recording_orders group by status order by status")
                .query().listOfRows());
        result.put("workloads",
                db.sql("""
                        select case when hours<=3 then 'SHORT' when hours<=8 then 'STANDARD' else 'LONG' end label,count(*) count
                        from recording_orders group by 1 order by 1
                        """)
                        .query().listOfRows());
        return result;
    }
}
