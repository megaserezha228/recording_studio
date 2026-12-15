package com.studio.api.filter;

import com.studio.api.domain.RecordingOrder;
import com.studio.api.domain.StudioClient;
import static com.studio.api.domain.StudioTypes.*;
import com.studio.api.error.Problem;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.*;
import jakarta.persistence.criteria.Predicate;
import java.util.*;

public record OrderFilter(String q, Integer clientId, Status status, Boolean paid, Load workload, String tag,
        Boolean archived, Integer hours, Comparison op) {
    public enum Comparison {
        EQ, GT, GE, LT, LE
    }
    public Specification<RecordingOrder> spec() {
        return (root, query, cb) -> {
            List<Predicate> terms = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String pattern = "%"
                        + q.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_")
                        + "%";
                var matchingClients = query.subquery(Integer.class);
                var client = matchingClients.from(StudioClient.class);
                matchingClients.select(client.get("id"))
                        .where(cb.like(cb.lower(client.get("fullName")), pattern, '!'));
                terms.add(cb.or(root.get("clientId").in(matchingClients),
                        cb.like(cb.lower(root.get("title")), pattern, '!'),
                        cb.like(cb.lower(root.get("description")), pattern, '!'),
                        cb.like(cb.lower(root.get("code")), pattern, '!')));
            }
            if (clientId != null)
                terms.add(cb.equal(root.get("clientId"), clientId));
            if (status != null)
                terms.add(cb.equal(root.get("status"), status));
            if (paid != null)
                terms.add(cb.equal(root.get("paid"), paid));
            if (archived != null)
                terms.add(cb.equal(root.get("archived"), archived));
            if (tag != null && !tag.isBlank())
                terms.add(cb.isMember(tag, root.get("tags")));
            if (workload != null)
                terms.add(switch (workload) {
                    case SHORT -> cb.le(root.get("hours"), 3);
                    case STANDARD -> cb.between(root.<Integer>get("hours"), 4, 8);
                    case LONG -> cb.ge(root.get("hours"), 9);
                });
            if (hours != null)
                terms.add(switch (op == null ? Comparison.EQ : op) {
                    case EQ -> cb.equal(root.get("hours"), hours);
                    case GT -> cb.gt(root.get("hours"), hours);
                    case GE -> cb.ge(root.get("hours"), hours);
                    case LT -> cb.lt(root.get("hours"), hours);
                    case LE -> cb.le(root.get("hours"), hours);
                });
            return cb.and(terms.toArray(Predicate[]::new));
        };
    }
    public static Pageable page(int page, int size, String sort, String direction) {
        if (page < 0 || size < 1 || size > 100)
            throw Problem.bad("Размер страницы от 1 до 100");
        if (!Set.of("code", "title", "recordingDate", "hours", "price", "createdAt", "updatedAt")
                .contains(sort))
            throw Problem.bad("Неизвестное поле сортировки");
        return PageRequest.of(page, size,
                Sort.by(Sort.Direction.fromString(direction), sort).and(Sort.by("uuid")));
    }
}
