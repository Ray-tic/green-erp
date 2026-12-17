package com.greenerp.sustainability.common;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class PeriodRules {

    private static final long MAX_PERIOD_DAYS = 366;

    private PeriodRules() {
    }

    public static void validate(LocalDate start, LocalDate end) {
        validate(start, end, LocalDate.now());
    }

    public static void validate(LocalDate start, LocalDate end, LocalDate today) {
        if (end.isBefore(start)) {
            throw new BusinessRuleException("La date de fin doit être postérieure ou égale à la date de début");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_PERIOD_DAYS) {
            throw new BusinessRuleException("La période ne peut pas dépasser " + MAX_PERIOD_DAYS + " jours");
        }
        if (end.isAfter(today)) {
            throw new BusinessRuleException("La période ne peut pas se terminer dans le futur");
        }
    }
}
