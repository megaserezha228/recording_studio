package com.studio.api.dto;

import org.springframework.data.domain.Page;
import java.util.List;

public record PageResult<T>(List<T> items, int page, int size, long total, int pages) {
    public static <T> PageResult<T> from(Page<T> page) {
        return new PageResult<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    public static <T> PageResult<T> of(List<T> items, int page, int size, long total) {
        return new PageResult<>(items, page, size, total, (int) Math.ceil(total / (double) size));
    }
}
