package com.studio.api.controller;

import com.studio.api.domain.StudioTypes.Mode;
import com.studio.api.service.CsvService;
import com.studio.api.filter.OrderFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/orders")
public record CsvController(CsvService csv) {
    public record Apply(@NotNull UUID previewId) {
    }
    @GetMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<String> export(@ModelAttribute OrderFilter filter) throws IOException {
        return ResponseEntity.ok().header("Content-Disposition", "attachment; filename=orders.csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(csv.export(filter));
    }
    @PostMapping(value = "/import/preview", consumes = "multipart/form-data")
    public CsvService.Preview preview(@RequestPart MultipartFile file, @RequestParam Mode mode)
            throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        return csv.preview(content.startsWith("\uFEFF") ? content.substring(1) : content, mode);
    }
    @PostMapping("/import/apply")
    public Map<String, Integer> apply(@Valid @RequestBody Apply input) {
        return Map.of("applied", csv.apply(input.previewId()));
    }
}
