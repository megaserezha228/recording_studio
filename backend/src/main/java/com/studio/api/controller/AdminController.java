package com.studio.api.controller;

import java.util.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.studio.api.dto.Accounts.*;
import com.studio.api.service.AdminService;

@RestController
@RequestMapping("/api/admin")
public record AdminController(AdminService admin) {
    @GetMapping("/users")
    public Map<String, Object> users(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return admin.users(page, size);
    }
    @PostMapping("/users")
    public UUID create(@Valid @RequestBody Edit input) {
        return admin.save(null, input);
    }
    @PutMapping("/users/{id}")
    public UUID edit(@PathVariable UUID id, @Valid @RequestBody Edit input) {
        return admin.save(id, input);
    }
    @PostMapping("/users/{id}/reset-password")
    public void reset(@PathVariable UUID id, @Valid @RequestBody Reset input) {
        admin.reset(id, input);
    }
    @GetMapping("/audit")
    public Map<String, Object> events(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "time") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        return admin.events(q, page, size, sort, direction);
    }
}
