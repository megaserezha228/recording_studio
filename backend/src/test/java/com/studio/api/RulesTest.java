package com.studio.api;

import com.studio.api.domain.*;
import com.studio.api.error.ApiError;
import com.studio.api.security.PasswordPolicy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class RulesTest {
    @Test
    void priceUsesOriginalStudioRatesAndUrgentSurcharge() {
        assertThat(RecordingType.SINGLE.price(Priority.HIGH, 4)).isEqualTo(14400);
        assertThat(RecordingType.ALBUM.price(Priority.MEDIUM, 4)).isEqualTo(10000);
    }

    @Test
    void completedOrderCannotReturnToWork() {
        assertThat(OrderStatus.COMPLETED.permits(OrderStatus.IN_PROGRESS)).isFalse();
        assertThat(OrderStatus.CONFIRMED.permits(OrderStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    void passwordPolicyEnforcesComplexityAndBcryptByteLimit() {
        PasswordPolicy.requireStrong("Password1234");
        assertThatThrownBy(() -> PasswordPolicy.requireStrong("password1234")).isInstanceOf(ApiError.class);
        assertThatThrownBy(() -> PasswordPolicy.requireStrong("Abc123" + "я".repeat(34))).isInstanceOf(ApiError.class);
    }
}
