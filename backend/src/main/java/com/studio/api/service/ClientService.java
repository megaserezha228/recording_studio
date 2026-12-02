package com.studio.api.service;

import com.studio.api.domain.Client;
import com.studio.api.dto.ClientData.*;
import com.studio.api.error.ApiError;
import com.studio.api.repository.ClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ClientService {
    private final ClientRepository clients;
    private final AuditService audit;

    public ClientService(ClientRepository clients, AuditService audit) {
        this.clients = clients;
        this.audit = audit;
    }

    @Transactional(readOnly=true)
    public List<Details> list() {
        return clients.findAllByOrderByFullNameAscIdAsc().stream().map(Details::from).toList();
    }

    public Client require(UUID id) {
        return clients.findByUuid(id).orElseThrow(() -> ApiError.missing("Клиент не найден"));
    }

    @Transactional
    public Details save(UUID id, Input input) {
        Client client = id == null ? new Client() : require(id);
        client.edit(input.name().strip(), input.email().strip().toLowerCase(Locale.ROOT),
                input.phone().strip(), input.role(), input.active());
        clients.saveAndFlush(client);
        audit.record(id == null ? "CLIENT_CREATE" : "CLIENT_UPDATE", "CLIENT", client.uuid(), "Справочник клиентов");
        return Details.from(client);
    }
}
