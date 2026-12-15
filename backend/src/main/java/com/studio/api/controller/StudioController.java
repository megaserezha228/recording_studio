package com.studio.api.controller;

import com.studio.api.service.StudioService;
import com.studio.api.dto.Orders.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public record StudioController(StudioService studio) {
    @GetMapping("/clients")
    public List<Map<String, Object>> clients() {
        return studio.clients();
    }
    @PostMapping("/clients")
    public int client(@Valid @RequestBody Client input) {
        return studio.client(null, input);
    }
    @PutMapping("/clients/{id}")
    public int client(@PathVariable int id, @Valid @RequestBody Client input) {
        return studio.client(id, input);
    }
    @DeleteMapping("/clients/{id}")
    public void deleteClient(@PathVariable int id) {
        studio.deleteClient(id);
    }
    @GetMapping("/analytics/summary")
    public Map<String, Object> summary() {
        return studio.summary();
    }
    @GetMapping("/orders/{order}/notes")
    public List<Map<String, Object>> notes(@PathVariable UUID order) {
        return studio.notes(order);
    }
    @PostMapping("/orders/{order}/notes")
    public UUID note(@PathVariable UUID order, @Valid @RequestBody Note input) {
        return studio.note(order, null, input);
    }
    @PutMapping("/orders/{order}/notes/{id}")
    public UUID note(@PathVariable UUID order, @PathVariable UUID id, @Valid @RequestBody Note input) {
        return studio.note(order, id, input);
    }
    @DeleteMapping("/orders/{order}/notes/{id}")
    public void removeNote(@PathVariable UUID order, @PathVariable UUID id) {
        studio.removeNote(order, id);
    }
}
