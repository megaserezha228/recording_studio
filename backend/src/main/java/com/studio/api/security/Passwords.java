package com.studio.api.security;

import com.studio.api.error.Problem;
import java.nio.charset.StandardCharsets;

public final class Passwords {
    private Passwords() {
    }
    public static void check(String value) {
        if (value == null || value.length() < 12 || value.getBytes(StandardCharsets.UTF_8).length > 72
                || value.chars().noneMatch(Character::isLetter)
                || value.chars().noneMatch(Character::isDigit))
            throw Problem.bad(
                    "Пароль должен содержать буквы и цифры, минимум 12 символов и максимум 72 байта UTF-8");
    }
}
