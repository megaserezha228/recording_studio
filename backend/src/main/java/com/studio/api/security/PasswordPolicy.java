package com.studio.api.security;

import com.studio.api.error.ApiError;
import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {
    private PasswordPolicy() {}

    public static void requireStrong(String password) {
        if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72
                || password.codePoints().noneMatch(Character::isUpperCase)
                || password.codePoints().noneMatch(Character::isLowerCase)
                || password.codePoints().noneMatch(Character::isDigit)) {
            throw ApiError.bad("Пароль должен содержать не менее 12 символов, заглавную и строчную буквы и цифру. Лимит BCrypt — 72 байта UTF-8");
        }
    }
}
