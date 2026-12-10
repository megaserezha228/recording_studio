package com.studio.mobile.util;

import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class StudioValues {
  public static final String[] STATUSES = {
    "CREATED", "CONFIRMED", "IN_PROGRESS", "COMPLETED", "CANCELLED"
  };
  private static final Map<String, String> names =
      Map.ofEntries(
          Map.entry("CREATED", "Создан"),
          Map.entry("CONFIRMED", "Подтверждён"),
          Map.entry("IN_PROGRESS", "В работе"),
          Map.entry("COMPLETED", "Завершён"),
          Map.entry("CANCELLED", "Отменён"),
          Map.entry("SHORT", "Короткая"),
          Map.entry("STANDARD", "Стандартная"),
          Map.entry("LONG", "Длинная"),
          Map.entry("true", "Да"),
          Map.entry("false", "Нет"),
          Map.entry("ADMIN", "Администратор"),
          Map.entry("EDITOR", "Редактор"),
          Map.entry("VIEWER", "Просмотр"));

  public static String label(String s) {
    return names.getOrDefault(s, s);
  }

  public static boolean password(String s) {
    return s.length() >= 12
        && s.getBytes(StandardCharsets.UTF_8).length <= 72
        && s.chars().anyMatch(Character::isLetter)
        && s.chars().anyMatch(Character::isDigit);
  }

  public static int hours(String s) {
    try {
      int n = Integer.parseInt(s);
      if (n >= 1 && n <= 12) return n;
    } catch (NumberFormatException ignored) {
    }
    throw new IllegalArgumentException("Длительность записи от 1 до 12 часов");
  }
}
