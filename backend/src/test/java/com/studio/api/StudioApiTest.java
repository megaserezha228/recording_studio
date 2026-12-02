package com.studio.api;

import com.studio.api.domain.*;
import com.studio.api.dto.OrderData.*;
import com.studio.api.filter.OrderSpecifications;
import com.studio.api.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class StudioApiTest {
    @Autowired OrderRepository orders;
    @Autowired ClientRepository clients;

    @Test
    void contextLoads() {}

    @Test
    @Transactional
    void searchEscapesWildcardsAndCombinesFilters() {
        Client client = new Client();
        client.edit("Исполнитель", "artist@example.org", "+79999999999", ClientRole.SOLO_ARTIST, true);
        clients.saveAndFlush(client);
        save(client, "TEST-1", "Тест 100%", 6, Set.of("вокал"));
        save(client, "TEST-2", "Тест 1000", 8, Set.of("вокал"));
        save(client, "TEST-3", "Тест 100%", 2, Set.of("вокал"));
        var result = orders.findAll(OrderSpecifications.match(new Filter("100%", client.uuid(), OrderStatus.CREATED,
                null, null, true, PriceBand.HIGH, "ВОКАЛ", Archive.ACTIVE, 4, Comparison.GTE)));
        assertThat(result).extracting(RecordingOrder::code).containsExactly("TEST-1");
    }

    private void save(Client client, String code, String title, int hours, Set<String> tags) {
        var order = new RecordingOrder();
        order.edit(new Input(code, title, "Описание", client.uuid(), OrderStatus.CREATED, RecordingType.SINGLE,
                Priority.HIGH, LocalDate.now().plusDays(1), hours, true, tags, null), client, tags);
        orders.saveAndFlush(order);
    }
}
