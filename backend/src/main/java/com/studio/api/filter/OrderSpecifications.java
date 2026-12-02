package com.studio.api.filter;

import com.studio.api.domain.RecordingOrder;
import com.studio.api.dto.OrderData.*;
import com.studio.api.error.ApiError;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import java.util.*;

public final class OrderSpecifications {
    private OrderSpecifications() {}

    public static Specification<RecordingOrder> match(Filter filter) {
        if (filter.hours() == null && filter.comparison() != null) {
            throw ApiError.bad("Для операции сравнения укажите количество часов");
        }
        return (order, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.archive() != Archive.ALL) {
                conditions.add(cb.equal(order.get("archived"), filter.archive() == Archive.ARCHIVED));
            }
            if (filter.q() != null && !filter.q().isBlank()) {
                String needle = "%" + filter.q().strip().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                conditions.add(cb.or(cb.like(cb.lower(order.get("title")), needle, '!'),
                        cb.like(cb.lower(order.get("description")), needle, '!'),
                        cb.like(cb.lower(order.get("code")), needle, '!'),
                        cb.like(cb.lower(order.get("client").get("fullName")), needle, '!')));
            }
            if (filter.clientId() != null) conditions.add(cb.equal(order.get("client").get("uuid"), filter.clientId()));
            if (filter.status() != null) conditions.add(cb.equal(order.get("status"), filter.status()));
            if (filter.type() != null) conditions.add(cb.equal(order.get("type"), filter.type()));
            if (filter.priority() != null) conditions.add(cb.equal(order.get("priority"), filter.priority()));
            if (filter.depositPaid() != null) conditions.add(cb.equal(order.get("depositPaid"), filter.depositPaid()));
            if (filter.priceBand() != null) conditions.add(cb.equal(order.get("priceBand"), filter.priceBand().name()));
            if (filter.tag() != null && !filter.tag().isBlank()) {
                conditions.add(cb.isMember(normalizeTag(filter.tag()), order.<Set<String>>get("tags")));
            }
            if (filter.hours() != null) {
                int hours = filter.hours();
                conditions.add(switch (filter.comparison() == null ? Comparison.EQ : filter.comparison()) {
                    case EQ -> cb.equal(order.get("hours"), hours);
                    case LT -> cb.lt(order.get("hours"), hours);
                    case LTE -> cb.le(order.get("hours"), hours);
                    case GT -> cb.gt(order.get("hours"), hours);
                    case GTE -> cb.ge(order.get("hours"), hours);
                });
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    public static String normalizeTag(String tag) {
        String normalized = tag.strip().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 32 || normalized.contains("|")
                || normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw ApiError.bad("Тег должен содержать от 1 до 32 символов без вертикальной черты или управляющих символов");
        }
        return normalized;
    }
}
