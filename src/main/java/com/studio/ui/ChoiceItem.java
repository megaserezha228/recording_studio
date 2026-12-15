package com.studio.ui;

import java.util.ArrayList;
import java.util.List;

public record ChoiceItem<T>(String label, T value) {

    @SafeVarargs
    public static <T> List<ChoiceItem<T>> withAll(String allLabel, T... values) {
        List<ChoiceItem<T>> items = new ArrayList<>();
        items.add(new ChoiceItem<>(allLabel, null));
        for (T value : values) {
            items.add(new ChoiceItem<>(value.toString(), value));
        }
        return items;
    }

    @Override
    public String toString() {
        return label;
    }
}
