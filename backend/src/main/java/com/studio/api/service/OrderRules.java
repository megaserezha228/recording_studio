package com.studio.api.service;

import com.studio.api.domain.RecordingOrder;
import com.studio.api.dto.Orders.Input;
import com.studio.api.error.Problem;
import java.time.LocalDate;
import com.studio.api.repository.StudioClientRepository;
import org.springframework.stereotype.Component;

@Component
public record OrderRules(StudioClientRepository clients) {
    public void validate(RecordingOrder existing, Input input) {
        if (existing != null && !existing.status.allows(input.status()))
            throw Problem.bad("Недопустимый переход статуса");
        if ((existing == null || !input.recordingDate().equals(existing.recordingDate))
                && input.recordingDate().isBefore(LocalDate.now()))
            throw Problem.bad("Новая дата записи не может быть в прошлом");
        if (existing == null || existing.clientId != input.clientId()) {
            if (clients.findByIdAndActiveTrue(input.clientId()).isEmpty())
                throw Problem.bad("Выберите действующего клиента");
        }
    }
}
