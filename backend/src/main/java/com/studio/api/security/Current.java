package com.studio.api.security;

import com.studio.api.dto.Accounts.Profile;
import org.springframework.security.core.context.SecurityContextHolder;

public final class Current {
    private Current() {
    }
    public static Profile user() {
        return (Profile) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
