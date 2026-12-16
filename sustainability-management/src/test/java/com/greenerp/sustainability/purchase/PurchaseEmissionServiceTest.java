package com.greenerp.sustainability.purchase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.sustainability.common.DataQuality;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PurchaseEmissionServiceTest {

    @Mock
    private PurchaseEmissionRepository repository;

    @InjectMocks
    private PurchaseEmissionService service;

    @Test
    void verifiedSupplierDataGivesAResultThatIsNotAnEstimate() {
        service.record(message(2, "5", "0.4000", "VERIFIED"));

        PurchaseEmission saved = savedEmission();
        assertThat(saved.getStatus()).isEqualTo(PurchaseEmissionStatus.CALCULATED);
        assertThat(saved.getResultKgCo2e()).isEqualByComparingTo("2");
        assertThat(saved.getDataQuality()).isEqualTo(DataQuality.VERIFIED);
        assertThat(saved.getEstimate()).isFalse();
        assertThat(saved.getMethod()).isEqualTo(PurchaseEmissionService.METHOD);
        assertThat(saved.getSource()).contains("EcoPack").contains("commande 3");
        assertThat(saved.getReceivedOn()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    void declaredSupplierDataGivesAnEstimate() {
        service.record(message(2, "8", "1.9000", "DECLARED"));

        PurchaseEmission saved = savedEmission();
        assertThat(saved.getResultKgCo2e()).isEqualByComparingTo("15.2");
        assertThat(saved.getEstimate()).isTrue();
    }

    @Test
    void missingSupplierDataIsRecordedWithoutInventingAValue() {
        service.record(message(2, "5", null, null));

        PurchaseEmission saved = savedEmission();
        assertThat(saved.getStatus()).isEqualTo(PurchaseEmissionStatus.NO_ENVIRONMENTAL_DATA);
        assertThat(saved.getResultKgCo2e()).isNull();
        assertThat(saved.getEstimate()).isNull();
    }

    @Test
    void version1MessageHasNoEnvironmentalData() {
        GoodsReceivedMessage legacy = new GoodsReceivedMessage(
                UUID.randomUUID(), 1, Instant.parse("2026-12-15T10:00:00Z"), 7L, 3L, 9L, "PAL-001", 2L,
                new BigDecimal("5"), "pcs", null, null, null, null, null);

        service.record(legacy);

        PurchaseEmission saved = savedEmission();
        assertThat(saved.getStatus()).isEqualTo(PurchaseEmissionStatus.NO_ENVIRONMENTAL_DATA);
        assertThat(saved.getSupplierName()).isEqualTo("inconnu");
    }

    @Test
    void redeliveredReceptionIsIgnored() {
        when(repository.existsByReceptionId(7L)).thenReturn(true);

        service.record(message(2, "5", "0.4000", "VERIFIED"));

        verify(repository, never()).save(any(PurchaseEmission.class));
    }

    @Test
    void unsupportedVersionIsRejected() {
        assertThatThrownBy(() -> service.record(message(3, "5", "0.4000", "VERIFIED")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non supportée");
    }

    private PurchaseEmission savedEmission() {
        ArgumentCaptor<PurchaseEmission> captor = ArgumentCaptor.forClass(PurchaseEmission.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    private GoodsReceivedMessage message(int version, String quantity, String co2ePerUnitKg, String dataQuality) {
        return new GoodsReceivedMessage(
                UUID.randomUUID(), version, Instant.parse("2026-12-15T10:00:00Z"), 7L, 3L, 9L, "PAL-001", 2L,
                new BigDecimal(quantity), "pcs", "EcoPack", "Tunisie", "ROAD",
                co2ePerUnitKg == null ? null : new BigDecimal(co2ePerUnitKg), dataQuality);
    }
}
