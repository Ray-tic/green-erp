package com.greenerp.sustainability.threshold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.sustainability.consumption.Consumption;
import com.greenerp.sustainability.consumption.ConsumptionRepository;
import com.greenerp.sustainability.emission.EmissionService;
import com.greenerp.sustainability.resource.ResourceType;
import com.greenerp.sustainability.waste.WasteRecordRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    private static final YearMonth MONTH = YearMonth.of(2026, 12);
    private static final LocalDate FIRST_DAY = LocalDate.of(2026, 12, 1);
    private static final LocalDate LAST_DAY = LocalDate.of(2026, 12, 31);

    @Mock
    private ThresholdRepository thresholdRepository;
    @Mock
    private AlertRepository alertRepository;
    @Mock
    private ConsumptionRepository consumptionRepository;
    @Mock
    private WasteRecordRepository wasteRepository;
    @Mock
    private EmissionService emissionService;

    @InjectMocks
    private AlertService service;

    @Test
    void exceededThresholdRaisesAnOpenAlert() {
        when(thresholdRepository.findByActiveTrue()).thenReturn(List.of(electricityThreshold("1000", null)));
        when(consumptionRepository.findByPeriodStartBetween(FIRST_DAY, LAST_DAY))
                .thenReturn(List.of(consumption("600", "Tunis"), consumption("500", "Tunis")));

        service.evaluate(MONTH);

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(AlertStatus.OPEN);
        assertThat(captor.getValue().getObservedValue()).isEqualByComparingTo("1100");
        assertThat(captor.getValue().getPeriodMonth()).isEqualTo(FIRST_DAY);
        assertThat(captor.getValue().getMessage()).contains("dépassé").contains("2026-12");
    }

    @Test
    void thresholdNotReachedRaisesNothing() {
        when(thresholdRepository.findByActiveTrue()).thenReturn(List.of(electricityThreshold("1000", null)));
        when(consumptionRepository.findByPeriodStartBetween(FIRST_DAY, LAST_DAY))
                .thenReturn(List.of(consumption("300", "Tunis")));

        service.evaluate(MONTH);

        verify(alertRepository, never()).save(any(Alert.class));
    }

    @Test
    void thresholdOfAnotherSiteIsIgnored() {
        when(thresholdRepository.findByActiveTrue()).thenReturn(List.of(electricityThreshold("1000", "Sfax")));
        when(consumptionRepository.findByPeriodStartBetween(FIRST_DAY, LAST_DAY))
                .thenReturn(List.of(consumption("2000", "Tunis")));

        service.evaluate(MONTH);

        verify(alertRepository, never()).save(any(Alert.class));
    }

    @Test
    void existingAlertIsUpdatedInsteadOfDuplicated() {
        Threshold threshold = electricityThreshold("1000", null);
        Alert existing = new Alert();
        existing.setStatus(AlertStatus.ACKNOWLEDGED);
        when(thresholdRepository.findByActiveTrue()).thenReturn(List.of(threshold));
        when(consumptionRepository.findByPeriodStartBetween(FIRST_DAY, LAST_DAY))
                .thenReturn(List.of(consumption("1500", "Tunis")));
        when(alertRepository.findByThresholdIdAndPeriodMonth(1L, FIRST_DAY)).thenReturn(Optional.of(existing));

        service.evaluate(MONTH);

        verify(alertRepository).save(existing);
        assertThat(existing.getObservedValue()).isEqualByComparingTo("1500");
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.ACKNOWLEDGED);
    }

    private Threshold electricityThreshold(String limit, String site) {
        Threshold threshold = new Threshold();
        threshold.setId(1L);
        threshold.setName("Électricité mensuelle");
        threshold.setMetric(ThresholdMetric.CONSUMPTION);
        threshold.setSubjectCode("ELECTRICITY");
        threshold.setSite(site);
        threshold.setLimitValue(new BigDecimal(limit));
        threshold.setUnit("kWh");
        threshold.setActive(true);
        return threshold;
    }

    private Consumption consumption(String quantity, String site) {
        ResourceType type = new ResourceType();
        type.setCode("ELECTRICITY");
        type.setUnit("kWh");
        Consumption consumption = new Consumption();
        consumption.setId(1L);
        consumption.setResourceType(type);
        consumption.setQuantity(new BigDecimal(quantity));
        consumption.setUnit("kWh");
        consumption.setSite(site);
        consumption.setPeriodStart(FIRST_DAY);
        return consumption;
    }
}
