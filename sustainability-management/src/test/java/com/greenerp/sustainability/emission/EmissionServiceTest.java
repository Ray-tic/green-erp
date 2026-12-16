package com.greenerp.sustainability.emission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.greenerp.sustainability.common.DataQuality;
import com.greenerp.sustainability.consumption.ConsumptionRepository;
import com.greenerp.sustainability.waste.WasteRecordRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EmissionServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 1);
    private static final String SOURCE = "Source de test";

    @Mock
    private EmissionFactorRepository factorRepository;
    @Mock
    private EmissionCalculationRepository calculationRepository;
    @Mock
    private ConsumptionRepository consumptionRepository;
    @Mock
    private WasteRecordRepository wasteRepository;

    @InjectMocks
    private EmissionService service;

    @Test
    void calculationKeepsTheFactorAndTheMethodUsed() {
        EmissionFactor factor = electricityFactor("kWh");
        givenApplicableFactor(factor);
        givenNoPreviousCalculation();
        when(calculationRepository.save(any(EmissionCalculation.class))).thenAnswer(call -> call.getArgument(0));

        EmissionCalculation result = service.calculate(input("1000", "kWh", DataQuality.DECLARED)).orElseThrow();

        assertThat(result.getResultKgCo2e()).isEqualByComparingTo("450");
        assertThat(result.getInputQuantity()).isEqualByComparingTo("1000");
        assertThat(result.getFactorValue()).isEqualByComparingTo("0.45");
        assertThat(result.getFactorUnit()).isEqualTo("kWh");
        assertThat(result.getFactorSource()).isEqualTo(SOURCE);
        assertThat(result.getFactorValidFrom()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(result.getMethod()).isEqualTo(EmissionService.METHOD);
        assertThat(result.getFactor()).isSameAs(factor);
    }

    @Test
    void resultFromUnverifiedDataIsAnEstimate() {
        givenApplicableFactor(electricityFactor("kWh"));
        givenNoPreviousCalculation();
        when(calculationRepository.save(any(EmissionCalculation.class))).thenAnswer(call -> call.getArgument(0));

        EmissionCalculation declared = service.calculate(input("10", "kWh", DataQuality.DECLARED)).orElseThrow();
        EmissionCalculation verified = service.calculate(input("10", "kWh", DataQuality.VERIFIED)).orElseThrow();

        assertThat(declared.isEstimate()).isTrue();
        assertThat(verified.isEstimate()).isFalse();
    }

    @Test
    void missingFactorGivesNoCalculationInsteadOfZero() {
        when(factorRepository.findApplicable(ActivityType.RESOURCE, "ELECTRICITY", DATE)).thenReturn(List.of());

        Optional<EmissionCalculation> result = service.calculate(input("1000", "kWh", DataQuality.DECLARED));

        assertThat(result).isEmpty();
        verifyNoInteractions(calculationRepository);
    }

    @Test
    void recalculationSupersedesThePreviousResult() {
        givenApplicableFactor(electricityFactor("kWh"));
        EmissionCalculation previous = new EmissionCalculation();
        when(calculationRepository.findBySourceTypeAndSourceIdAndSupersededAtIsNull(EmissionSourceType.CONSUMPTION, 5L))
                .thenReturn(Optional.of(previous));
        when(calculationRepository.save(any(EmissionCalculation.class))).thenAnswer(call -> call.getArgument(0));

        service.calculate(input("1000", "kWh", DataQuality.DECLARED));

        assertThat(previous.getSupersededAt()).isNotNull();
        verify(calculationRepository).flush();
    }

    @Test
    void factorWithAnotherUnitIsRejected() {
        givenApplicableFactor(electricityFactor("MWh"));

        assertThatThrownBy(() -> service.calculate(input("1000", "kWh", DataQuality.DECLARED)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MWh");
    }

    private void givenApplicableFactor(EmissionFactor factor) {
        when(factorRepository.findApplicable(ActivityType.RESOURCE, "ELECTRICITY", DATE)).thenReturn(List.of(factor));
    }

    private void givenNoPreviousCalculation() {
        when(calculationRepository.findBySourceTypeAndSourceIdAndSupersededAtIsNull(EmissionSourceType.CONSUMPTION, 5L))
                .thenReturn(Optional.empty());
    }

    private EmissionInput input(String quantity, String unit, DataQuality quality) {
        return new EmissionInput(
                EmissionSourceType.CONSUMPTION, 5L, ActivityType.RESOURCE, "ELECTRICITY",
                new BigDecimal(quantity), unit, quality, DATE);
    }

    private EmissionFactor electricityFactor(String unit) {
        EmissionFactor factor = new EmissionFactor();
        factor.setId(10L);
        factor.setActivityType(ActivityType.RESOURCE);
        factor.setSubjectCode("ELECTRICITY");
        factor.setValueKgCo2ePerUnit(new BigDecimal("0.450000"));
        factor.setUnit(unit);
        factor.setSource(SOURCE);
        factor.setValidFrom(LocalDate.of(2026, 1, 1));
        return factor;
    }
}
