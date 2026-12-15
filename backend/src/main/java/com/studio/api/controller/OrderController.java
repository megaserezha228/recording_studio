package com.studio.api.controller;

import java.util.*;
import jakarta.validation.Valid;
import com.studio.api.dto.Orders.*;
import com.studio.api.filter.OrderFilter;
import com.studio.api.service.OrderService;
import com.studio.api.error.Problem;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public record OrderController(OrderService orders) {
    @GetMapping
    public Page<View> list(@ModelAttribute OrderFilter filter, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "recordingDate") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        return orders.list(filter, OrderFilter.page(page, size, sort, direction));
    }
    @GetMapping("/{id}")
    public View one(@PathVariable UUID id) {
        return orders.one(id);
    }
    @PostMapping
    public View create(@Valid @RequestBody Input input) {
        return orders.save(null, input);
    }
    @PutMapping("/{id}")
    public View edit(@PathVariable UUID id, @Valid @RequestBody Input input) {
        return orders.save(id, input);
    }
    @DeleteMapping("/{id}")
    public View archive(@PathVariable UUID id, @RequestParam long version) {
        return orders.archive(id, true, version);
    }
    @PostMapping("/{id}/restore")
    public View restore(@PathVariable UUID id, @RequestParam long version) {
        return orders.archive(id, false, version);
    }
    @DeleteMapping("/{id}/permanent")
    public void permanent(@PathVariable UUID id, @RequestParam long version) {
        orders.permanent(id, version);
    }
    @PostMapping("/bulk")
    public BulkResult bulk(@Valid @RequestBody Bulk request) {
        List<UUID> success = new ArrayList<>();
        List<Failure> errors = new ArrayList<>();
        for (UUID id : request.ids()) {
            try {
                orders.bulkOne(id, request);
                success.add(id);
            } catch (Problem e) {
                errors.add(new Failure(id, e.getMessage()));
            } catch (ConcurrencyFailureException e) {
                errors.add(new Failure(id, "Заказ изменён другим пользователем"));
            }
        }
        return new BulkResult(success, errors);
    }
}
