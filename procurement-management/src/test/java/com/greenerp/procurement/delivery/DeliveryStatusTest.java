package com.greenerp.procurement.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeliveryStatusTest {

    @Test
    void activeShipmentsCanProgressOrBeCancelled() {
        assertThat(DeliveryStatus.PLANNED.canTransitionTo(DeliveryStatus.IN_TRANSIT)).isTrue();
        assertThat(DeliveryStatus.PLANNED.canTransitionTo(DeliveryStatus.CANCELLED)).isTrue();
        assertThat(DeliveryStatus.IN_TRANSIT.canTransitionTo(DeliveryStatus.DELIVERED)).isTrue();
        assertThat(DeliveryStatus.IN_TRANSIT.canTransitionTo(DeliveryStatus.PLANNED)).isFalse();
    }

    @Test
    void closedShipmentsAreTerminal() {
        for (DeliveryStatus next : DeliveryStatus.values()) {
            assertThat(DeliveryStatus.DELIVERED.canTransitionTo(next)).isFalse();
            assertThat(DeliveryStatus.CANCELLED.canTransitionTo(next)).isFalse();
        }
    }

    @Test
    void onlyPlannedAndInTransitAreActive() {
        assertThat(DeliveryStatus.ACTIVE).containsExactly(DeliveryStatus.PLANNED, DeliveryStatus.IN_TRANSIT);
    }
}
