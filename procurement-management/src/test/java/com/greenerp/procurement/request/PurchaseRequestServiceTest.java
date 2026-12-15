package com.greenerp.procurement.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.procurement.event.LowStockDetectedMessage;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PurchaseRequestServiceTest {

    private static final UUID EVENT_ID = UUID.randomUUID();

    @Mock
    private PurchaseRequestRepository repository;

    @Test
    void lowStockEventCreatesRequestToRestockTwiceTheThreshold() {
        PurchaseRequestService service = new PurchaseRequestService(repository, 2, false);
        when(repository.existsBySourceEventId(EVENT_ID)).thenReturn(false);

        service.createFromLowStock(event(1, "10", "7"));

        ArgumentCaptor<PurchaseRequest> captor = ArgumentCaptor.forClass(PurchaseRequest.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getRequestedQuantity()).isEqualByComparingTo("13");
        assertThat(captor.getValue().getStatus()).isEqualTo(PurchaseRequestStatus.PENDING_VALIDATION);
        assertThat(captor.getValue().getSourceEventId()).isEqualTo(EVENT_ID);
    }

    @Test
    void autoValidationCreatesAValidatedRequest() {
        PurchaseRequestService service = new PurchaseRequestService(repository, 2, true);
        when(repository.existsBySourceEventId(EVENT_ID)).thenReturn(false);

        service.createFromLowStock(event(1, "10", "7"));

        ArgumentCaptor<PurchaseRequest> captor = ArgumentCaptor.forClass(PurchaseRequest.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(PurchaseRequestStatus.VALIDATED);
    }

    @Test
    void redeliveredEventIsIgnored() {
        PurchaseRequestService service = new PurchaseRequestService(repository, 2, false);
        when(repository.existsBySourceEventId(EVENT_ID)).thenReturn(true);

        service.createFromLowStock(event(1, "10", "7"));

        verify(repository, never()).save(any(PurchaseRequest.class));
    }

    @Test
    void unsupportedEventVersionIsRejected() {
        PurchaseRequestService service = new PurchaseRequestService(repository, 2, false);

        assertThatThrownBy(() -> service.createFromLowStock(event(2, "10", "7")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non supportée");
    }

    private LowStockDetectedMessage event(int version, String threshold, String current) {
        return new LowStockDetectedMessage(
                EVENT_ID, version, Instant.now(), 1L, "PAL-001", "Palette", new BigDecimal(current),
                new BigDecimal(threshold), "pcs");
    }
}
