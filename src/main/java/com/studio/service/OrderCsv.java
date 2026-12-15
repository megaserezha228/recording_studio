package com.studio.service;

import com.studio.model.RecordingOrder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;

public final class OrderCsv {
    private OrderCsv() {}

    public static void write(Path file, List<RecordingOrder> orders) throws IOException {
        try (var writer = Files.newBufferedWriter(file)) {
            writer.write("\uFEFFНомер;Название;Клиент;Тип;Дата;Часы;Стоимость;Приоритет;Статус;Описание\r\n");
            for (RecordingOrder order : orders) {
                writer.write(row(order.getId(), order.getTitle(), order.getClientName(), order.getType(),
                        order.getRecordingDate(), order.getHours(), order.getPrice(), order.getPriority(),
                        order.getStatus(), order.getDescription()));
            }
        }
    }

    private static String row(Object... values) {
        StringJoiner line = new StringJoiner(";", "", "\r\n");
        for (Object value : values) {
            String text = value == null ? "" : value.toString();
            if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
                text = "'" + text;
            }
            line.add("\"" + text.replace("\"", "\"\"") + "\"");
        }
        return line.toString();
    }
}
