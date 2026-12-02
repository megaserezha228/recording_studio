package com.studio.api.filter;

import com.studio.api.error.ApiError;
import org.springframework.data.domain.*;
import java.util.Map;

public final class PageRequestFactory {
    private PageRequestFactory() {}

    public static PageRequest of(int page, int size, String sort, String direction, Map<String, String> fields) {
        if (page < 0 || size < 1 || size > 100 || !fields.containsKey(sort)
                || (long) page * size > Integer.MAX_VALUE) {
            throw ApiError.bad("Недопустимый размер страницы, номер страницы или поле сортировки");
        }
        Sort.Direction order;
        try {
            order = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException ex) {
            throw ApiError.bad("Направление сортировки должно быть asc или desc");
        }
        return PageRequest.of(page, size, Sort.by(order, fields.get(sort)).and(Sort.by("id")));
    }
}
