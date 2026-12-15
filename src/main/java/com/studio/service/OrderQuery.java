package com.studio.service;

import com.studio.model.OrderStatus;
import com.studio.model.Priority;
import com.studio.model.RecordingType;

public record OrderQuery(String keyword,
                         OrderStatus status,
                         RecordingType type,
                         Priority priority,
                         OrderSortField sortField,
                         boolean ascending) {

    public static OrderQuery all() {
        return new OrderQuery("", null, null, null, OrderSortField.RECORDING_DATE, true);
    }
}
