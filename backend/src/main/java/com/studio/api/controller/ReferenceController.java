package com.studio.api.controller;

import com.studio.api.dto.ClientData.*;
import com.studio.api.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ReferenceController {
    private final ClientService clients;
    private final AnalyticsService analytics;
    public ReferenceController(ClientService clients, AnalyticsService analytics) {
        this.clients = clients;
        this.analytics = analytics;
    }

    @GetMapping("/clients")
    List<Details> clients() { return clients.list(); }
    @PostMapping("/clients") @PreAuthorize("hasRole('ADMIN')") @ResponseStatus(HttpStatus.CREATED)
    Details create(@Valid @RequestBody Input input) { return clients.save(null, input); }
    @PutMapping("/clients/{id}") @PreAuthorize("hasRole('ADMIN')")
    Details update(@PathVariable UUID id, @Valid @RequestBody Input input) { return clients.save(id, input); }
    @GetMapping("/analytics/summary")
    AnalyticsService.Summary summary() { return analytics.summary(); }
}
