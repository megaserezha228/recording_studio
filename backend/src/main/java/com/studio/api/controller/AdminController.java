package com.studio.api.controller;

import com.studio.api.dto.AuthData.*;
import com.studio.api.dto.PageResult;
import com.studio.api.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AuthService auth;
    private final AuditService audit;
    public AdminController(AuthService auth, AuditService audit) {
        this.auth = auth;
        this.audit = audit;
    }

    @GetMapping("/users")
    PageResult<User> users(@RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return auth.page(page, size);
    }
    @PostMapping("/users") @ResponseStatus(HttpStatus.CREATED)
    User create(@Valid @RequestBody UserCreate input) { return auth.create(input); }
    @PutMapping("/users/{id}")
    User update(@AuthenticationPrincipal User actor, @PathVariable UUID id, @Valid @RequestBody UserInput input) {
        return auth.update(actor, id, input);
    }
    @PostMapping("/users/{id}/reset-password") @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@PathVariable UUID id, @Valid @RequestBody PasswordReset input) { auth.reset(id, input.temporaryPassword()); }

    @GetMapping("/audit")
    PageResult<AuditService.Event> audit(@RequestParam(defaultValue="") String q,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="occurredAt") String sort, @RequestParam(defaultValue="desc") String direction) {
        return audit.search(q, page, size, sort, direction);
    }
}
