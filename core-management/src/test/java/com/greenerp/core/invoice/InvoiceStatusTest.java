package com.greenerp.core.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InvoiceStatusTest {

    @Test
    void issuedInvoiceCanBePaidOrCancelled() {
        assertThat(InvoiceStatus.ISSUED.canTransitionTo(InvoiceStatus.PAID)).isTrue();
        assertThat(InvoiceStatus.ISSUED.canTransitionTo(InvoiceStatus.CANCELLED)).isTrue();
        assertThat(InvoiceStatus.ISSUED.canTransitionTo(InvoiceStatus.ISSUED)).isFalse();
    }

    @Test
    void paidAndCancelledInvoicesAreTerminal() {
        for (InvoiceStatus next : InvoiceStatus.values()) {
            assertThat(InvoiceStatus.PAID.canTransitionTo(next)).isFalse();
            assertThat(InvoiceStatus.CANCELLED.canTransitionTo(next)).isFalse();
        }
    }
}
