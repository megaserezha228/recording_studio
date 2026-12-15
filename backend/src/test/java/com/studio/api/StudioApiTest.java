package com.studio.api;

import com.studio.api.domain.RecordingOrder;
import static com.studio.api.domain.StudioTypes.*;
import com.studio.api.error.Problem;
import com.studio.api.filter.OrderFilter;
import com.studio.api.repository.OrderRepository;
import com.studio.api.security.Passwords;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:studio;MODE=PostgreSQL",
        "spring.datasource.username=sa", "spring.datasource.password=", "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop", "app.bootstrap-enabled=false",
        "app.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="})
@AutoConfigureMockMvc
class StudioApiTest {
    @Autowired
    MockMvc http;
    @Autowired
    OrderRepository orders;

    @Test
    void contextServesHealthAndProtectsOrders() throws Exception {
        http.perform(get("/actuator/health")).andExpect(status().isOk());
        http.perform(get("/api/orders")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401)).andExpect(header().exists("X-Correlation-ID"));
    }

    @Test
    void refreshValidatesItsOwnTokenEvenWithAnExpiredAccessHeader() throws Exception {
        http.perform(post("/api/auth/refresh").header("Authorization", "Bearer expired")
                .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void priceIncludesHighPrioritySurcharge() {
        assertThat(Type.SINGLE.price(4, Priority.HIGH)).isEqualTo(14400);
        assertThat(Type.SINGLE.price(4, Priority.MEDIUM)).isEqualTo(12000);
    }

    @Test
    void rejectsWeakPasswordsAndOversizedUtf8Input() {
        assertThatThrownBy(() -> Passwords.check("music123")).isInstanceOf(Problem.class);
        assertThatThrownBy(() -> Passwords.check("ы".repeat(36) + "1")).isInstanceOf(Problem.class);
        assertThatCode(() -> Passwords.check("Recording2026!")).doesNotThrowAnyException();
    }

    @Test
    @Transactional
    void searchTreatsPercentLiterallyAndCombinesFilters() {
        RecordingOrder first = new RecordingOrder();
        first.uuid = UUID.randomUUID();
        first.title = "Сингл 100%";
        first.hours = 4;
        first.tags.add("вокал");
        orders.saveAndFlush(first);
        RecordingOrder other = new RecordingOrder();
        other.uuid = UUID.randomUUID();
        other.title = "Сингл 1000";
        other.hours = 4;
        other.tags.add("вокал");
        orders.saveAndFlush(other);
        OrderFilter filter = new OrderFilter("100%", null, null, null, Load.STANDARD, "вокал", false, 3,
                OrderFilter.Comparison.GT);
        assertThat(orders.findAll(filter.spec())).extracting(o -> o.uuid).containsExactly(first.uuid);
    }
}
