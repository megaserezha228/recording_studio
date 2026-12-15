package com.studio.model;

public enum ClientRole {
    SOLO_ARTIST("Сольный исполнитель"),
    BAND("Группа"),
    PRODUCER("Продюсер"),
    LABEL("Лейбл");

    private final String title;

    ClientRole(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    @Override
    public String toString() {
        return title;
    }
}
