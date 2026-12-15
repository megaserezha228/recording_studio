package com.studio.api.service;

import com.studio.api.domain.RecordingOrder;
import static com.studio.api.domain.StudioTypes.*;
import com.studio.api.dto.Orders.*;
import com.studio.api.error.Problem;
import com.studio.api.filter.OrderFilter;
import com.studio.api.repository.OrderRepository;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrderService {
    private final OrderRepository orders;
    private final OrderRules rules;
    private final AuditService audit;

    public OrderService(OrderRepository orders, OrderRules rules, AuditService audit) {
        this.orders = orders;
        this.rules = rules;
        this.audit = audit;
    }
    private RecordingOrder get(UUID id) {
        return orders.findById(id).orElseThrow(Problem::missing);
    }
    public View one(UUID id) {
        return View.of(get(id));
    }
    public Page<View> list(OrderFilter filter, Pageable page) {
        return orders.findAll(filter.spec(), page).map(View::of);
    }
    public List<View> export(OrderFilter filter) {
        return orders.findAll(filter.spec(), Sort.by("code")).stream().map(View::of).toList();
    }
    private void version(RecordingOrder o, Long expected) {
        if (expected == null)
            throw Problem.bad("Укажите version");
        if (!expected.equals(o.version))
            throw Problem.conflict("Заказ изменён. Откройте его заново");
    }
    private void status(RecordingOrder o, Status next) {
        if (next == null || !o.status.allows(next))
            throw Problem.bad("Недопустимый переход статуса");
        o.status = next;
    }
    public View save(UUID id, Input input) {
        boolean fresh = id == null;
        RecordingOrder o = fresh ? new RecordingOrder() : get(id);
        if (fresh) {
            o.uuid = UUID.randomUUID();
            o.createdAt = LocalDateTime.now();
        } else {
            version(o, input.version());
        }
        rules.validate(fresh ? null : o, input);
        o.status = input.status();
        o.code = input.code();
        o.title = input.title().trim();
        o.description = input.description().trim();
        o.type = input.type();
        o.priority = input.priority();
        o.hours = input.hours();
        o.price = o.type.price(o.hours, o.priority);
        o.clientId = input.clientId();
        o.recordingDate = input.recordingDate();
        o.paid = input.paid();
        o.tags.clear();
        input.tags().forEach(tag -> o.tags.add(tag.trim()));
        o.updatedAt = LocalDateTime.now();
        orders.saveAndFlush(o);
        audit.log(fresh ? "CREATE" : "UPDATE", "ORDER", o.uuid, o.code);
        return View.of(o);
    }
    public View archive(UUID id, boolean archived, long expected) {
        RecordingOrder o = get(id);
        version(o, expected);
        o.archived = archived;
        return changed(o, archived ? "ARCHIVE" : "RESTORE");
    }
    private View changed(RecordingOrder o, String event) {
        o.updatedAt = LocalDateTime.now();
        orders.flush();
        audit.log(event, "ORDER", o.uuid, o.code);
        return View.of(o);
    }
    public void permanent(UUID id, long expected) {
        RecordingOrder o = get(id);
        version(o, expected);
        if (!o.archived)
            throw Problem.bad("Сначала архивируйте заказ");
        orders.delete(o);
        audit.log("DELETE", "ORDER", id, o.code);
    }
    public void bulkOne(UUID id, Bulk request) {
        RecordingOrder o = get(id);
        switch (request.operation()) {
            case ARCHIVE -> o.archived = true;
            case RESTORE -> o.archived = false;
            case STATUS -> status(o, request.status());
            case ADD_TAG, REMOVE_TAG -> {
                if (request.tag() == null || request.tag().isBlank())
                    throw Problem.bad("Введите тег");
                String tag = request.tag().trim();
                if (request.operation() == Operation.ADD_TAG) {
                    o.tags.add(tag);
                    if (o.tags.size() > 30)
                        throw Problem.bad("Максимум 30 тегов");
                } else
                    o.tags.remove(tag);
            }
        }
        changed(o, request.operation().name());
    }
}
