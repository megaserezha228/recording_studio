package com.studio.api.service;

import com.studio.api.domain.*;
import com.studio.api.dto.OrderData.*;
import com.studio.api.dto.PageResult;
import com.studio.api.error.ApiError;
import com.studio.api.filter.*;
import com.studio.api.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {
    private static final Map<String, String> SORT = Map.of("recordingDate", "recordingDate", "title", "title",
            "price", "price", "hours", "hours", "createdAt", "createdAt", "code", "code");
    private final OrderRepository orders;
    private final ClientService clients;
    private final AuditService audit;
    private final boolean allowDeletion;
    private final TransactionTemplate transactions;

    public OrderService(OrderRepository orders, ClientService clients, AuditService audit, PlatformTransactionManager manager,
                        @Value("${app.permanent-delete}") boolean allowDeletion) {
        this.orders = orders;
        this.clients = clients;
        this.audit = audit;
        this.allowDeletion = allowDeletion;
        transactions = new TransactionTemplate(manager);
    }

    @Transactional(readOnly=true)
    public PageResult<Details> list(Filter filter, int page, int size, String sort, String direction) {
        return PageResult.from(orders.findAll(OrderSpecifications.match(filter),
                PageRequestFactory.of(page, size, sort, direction, SORT)).map(Details::from));
    }

    public Slice<Details> exportPage(Filter filter, int page, String sort, String direction) {
        var request = PageRequestFactory.of(page, 100, sort, direction, SORT);
        return orders.findBy(OrderSpecifications.match(filter), query -> query.slice(request)).map(Details::from);
    }

    @Transactional(readOnly=true)
    public Details get(UUID id) { return Details.from(require(id)); }

    public RecordingOrder require(UUID id) {
        return orders.findByUuid(id).orElseThrow(() -> ApiError.missing("Заказ не найден"));
    }

    @Transactional
    public Details save(UUID id, Input input) {
        RecordingOrder order = id == null ? new RecordingOrder() : require(id);
        if (id != null && !Objects.equals(order.version(), input.version())) {
            throw ApiError.conflict("Запись уже изменена. Обновите её перед повторной попыткой");
        }
        apply(order, input, id == null);
        return Details.from(order);
    }

    @Transactional(readOnly=true)
    public Long checkImport(Input input, ImportMode mode) {
        var existing = orders.findByCode(input.code());
        if (existing.isPresent() && mode == ImportMode.CREATE_ONLY) {
            throw ApiError.conflict("Код уже используется");
        }
        validate(existing.orElse(null), input);
        normalizedTags(input);
        return existing.map(RecordingOrder::version).orElse(null);
    }

    @Transactional
    public boolean importRow(Input input, Long expectedVersion) {
        var existing = orders.findByCode(input.code());
        if (!Objects.equals(existing.map(RecordingOrder::version).orElse(null), expectedVersion)) {
            throw ApiError.conflict("Заказ изменился во время импорта");
        }
        apply(existing.orElseGet(RecordingOrder::new), input, existing.isEmpty());
        return existing.isEmpty();
    }

    private void apply(RecordingOrder order, Input input, boolean creating) {
        Client client = validate(creating ? null : order, input);
        order.edit(input, client, normalizedTags(input));
        orders.saveAndFlush(order);
        audit.record(creating ? "ORDER_CREATE" : "ORDER_UPDATE", "ORDER", order.uuid(), order.code());
    }

    private Client validate(RecordingOrder order, Input input) {
        Client client = clients.require(input.clientId());
        if (!client.active() && (order == null || !order.client().uuid().equals(client.uuid()))) {
            throw ApiError.bad("Для заказа требуется активный клиент");
        }
        if ((order == null || !input.recordingDate().equals(order.recordingDate()))
                && input.recordingDate().isBefore(LocalDate.now())) {
            throw ApiError.bad("Дата записи не может быть в прошлом");
        }
        if (order != null && order.archived()) throw ApiError.conflict("Сначала восстановите заказ из архива");
        if (order == null && input.status() != OrderStatus.CREATED) throw ApiError.bad("Новый заказ должен иметь статус «Создан»");
        if (order != null) verifyTransition(order, input.status());
        return client;
    }

    private static Set<String> normalizedTags(Input input) {
        return input.tags().stream().map(OrderSpecifications::normalizeTag).collect(Collectors.toSet());
    }

    private static void verifyTransition(RecordingOrder order, OrderStatus next) {
        if (!order.status().permits(next)) throw ApiError.bad("Этот переход статуса недоступен");
    }

    @Transactional
    public Details archive(UUID id, boolean archived) {
        RecordingOrder order = require(id);
        if (order.archived() != archived) {
            order.archive(archived);
            orders.flush();
            audit.record(archived ? "ORDER_ARCHIVE" : "ORDER_RESTORE", "ORDER", order.uuid(), order.code());
        }
        return Details.from(order);
    }

    @Transactional
    public void permanent(UUID id) {
        if (!allowDeletion) throw new ApiError(HttpStatus.FORBIDDEN, "Окончательное удаление отключено в настройках");
        RecordingOrder order = require(id);
        if (!order.archived()) throw ApiError.conflict("Сначала архивируйте заказ");
        orders.delete(order);
        orders.flush();
        audit.record("ORDER_DELETE", "ORDER", id, order.code());
    }

    public BulkResult bulk(Bulk input) {
        if (input.action() == BulkAction.STATUS && input.status() == null) throw ApiError.bad("Укажите статус");
        String tag = switch (input.action()) {
            case ADD_TAG, REMOVE_TAG -> {
                if (input.tag() == null) throw ApiError.bad("Укажите тег");
                yield OrderSpecifications.normalizeTag(input.tag());
            }
            default -> null;
        };
        List<UUID> successful = new ArrayList<>();
        List<Failed> errors = new ArrayList<>();
        for (UUID id : input.ids()) {
            try {
                transactions.executeWithoutResult(transaction -> {
                    RecordingOrder order = require(id);
                    if (order.archived() && input.action() != BulkAction.ARCHIVE && input.action() != BulkAction.RESTORE)
                        throw ApiError.conflict("Сначала восстановите заказ из архива");
                    switch (input.action()) {
                        case ARCHIVE -> order.archive(true);
                        case RESTORE -> order.archive(false);
                        case STATUS -> {
                            verifyTransition(order, input.status());
                            order.status(input.status());
                        }
                        case ADD_TAG -> {
                            if (order.tags().size() >= 20 && !order.tags().contains(tag)) throw ApiError.bad("У заказа уже 20 тегов");
                            order.tag(tag, true);
                        }
                        case REMOVE_TAG -> order.tag(tag, false);
                    }
                    audit.record("BULK_" + input.action(), "ORDER", id, order.code());
                });
                successful.add(id);
            } catch (ApiError ex) {
                errors.add(new Failed(id, ex.getMessage()));
            } catch (OptimisticLockingFailureException | DataIntegrityViolationException ex) {
                errors.add(new Failed(id, "Конфликт данных. Обновите заказ"));
            }
        }
        return new BulkResult(successful, errors);
    }
}
