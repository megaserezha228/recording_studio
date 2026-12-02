package com.studio.api.controller;

import com.studio.api.dto.AuthData.User;
import com.studio.api.dto.OrderData.*;
import com.studio.api.dto.PageResult;
import com.studio.api.service.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private static final String EDIT = "hasAnyRole('EDITOR','ADMIN')";
    private static final String ADMIN = "hasRole('ADMIN')";
    private final OrderService orders;
    private final NoteService notes;
    private final CsvService csv;

    public OrderController(OrderService orders, NoteService notes, CsvService csv) {
        this.orders = orders;
        this.notes = notes;
        this.csv = csv;
    }

    @GetMapping
    PageResult<Details> list(@Valid @ParameterObject @ModelAttribute Filter filter,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="recordingDate") String sort, @RequestParam(defaultValue="desc") String direction) {
        return orders.list(filter, page, size, sort, direction);
    }

    @GetMapping("/{id}")
    Details get(@PathVariable UUID id) { return orders.get(id); }
    @PostMapping @PreAuthorize(EDIT) @ResponseStatus(HttpStatus.CREATED)
    Details create(@Valid @RequestBody Input input) { return orders.save(null, input); }
    @PutMapping("/{id}") @PreAuthorize(EDIT)
    Details change(@PathVariable UUID id, @Valid @RequestBody Input input) { return orders.save(id, input); }
    @DeleteMapping("/{id}") @PreAuthorize(EDIT)
    Details archive(@PathVariable UUID id) { return orders.archive(id, true); }
    @PostMapping("/{id}/restore") @PreAuthorize(EDIT)
    Details restore(@PathVariable UUID id) { return orders.archive(id, false); }
    @DeleteMapping("/{id}/permanent") @PreAuthorize(ADMIN) @ResponseStatus(HttpStatus.NO_CONTENT)
    void permanent(@PathVariable UUID id) { orders.permanent(id); }
    @PostMapping("/bulk") @PreAuthorize(EDIT)
    BulkResult bulk(@Valid @RequestBody Bulk input) { return orders.bulk(input); }

    @GetMapping("/{id}/notes")
    List<Note> notes(@PathVariable UUID id) { return notes.list(id); }
    @PostMapping("/{id}/notes") @PreAuthorize(EDIT) @ResponseStatus(HttpStatus.CREATED)
    Note addNote(@PathVariable UUID id, @AuthenticationPrincipal User user, @Valid @RequestBody NoteInput input) {
        return notes.save(id, null, user, input);
    }
    @PutMapping("/{id}/notes/{note}") @PreAuthorize(EDIT)
    Note editNote(@PathVariable UUID id, @PathVariable UUID note, @AuthenticationPrincipal User user,
                  @Valid @RequestBody NoteInput input) { return notes.save(id, note, user, input); }
    @DeleteMapping("/{id}/notes/{note}") @PreAuthorize(EDIT) @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteNote(@PathVariable UUID id, @PathVariable UUID note) { notes.delete(id, note); }

    @PostMapping(path="/import/preview", consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize(EDIT)
    CsvService.Preview preview(@RequestPart MultipartFile file, @RequestParam ImportMode mode,
                              @AuthenticationPrincipal User user) throws IOException {
        return csv.preview(user.id(), file, mode);
    }
    @PostMapping(path="/import/apply", consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize(EDIT)
    CsvService.Applied apply(@RequestPart MultipartFile file, @RequestParam UUID previewId,
                            @AuthenticationPrincipal User user) throws IOException {
        return csv.apply(user.id(), file, previewId);
    }
    @GetMapping(value="/export", produces="text/csv")
    void export(@Valid @ParameterObject @ModelAttribute Filter filter,
            @RequestParam(defaultValue="recordingDate") String sort, @RequestParam(defaultValue="desc") String direction,
            HttpServletResponse response) throws IOException {
        response.setContentType("text/csv");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=recording-orders.csv");
        csv.export(filter, sort, direction, response.getWriter());
    }
}
