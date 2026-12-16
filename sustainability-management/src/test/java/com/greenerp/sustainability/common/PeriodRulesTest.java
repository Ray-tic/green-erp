package com.greenerp.sustainability.common;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PeriodRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @Test
    void acceptsAPastPeriod() {
        assertThatCode(() -> PeriodRules.validate(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), TODAY))
                .doesNotThrowAnyException();
    }

    @Test
    void acceptsAPeriodEndingToday() {
        assertThatCode(() -> PeriodRules.validate(LocalDate.of(2026, 12, 1), TODAY, TODAY)).doesNotThrowAnyException();
    }

    @Test
    void rejectsAnEndBeforeTheStart() {
        assertThatThrownBy(() -> PeriodRules.validate(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1), TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("date de fin");
    }

    @Test
    void rejectsAPeriodLongerThanAYear() {
        assertThatThrownBy(() -> PeriodRules.validate(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 6, 1), TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("366 jours");
    }

    @Test
    void rejectsAPeriodEndingInTheFuture() {
        assertThatThrownBy(() -> PeriodRules.validate(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 20), TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("futur");
    }
}
