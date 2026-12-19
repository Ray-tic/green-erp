package com.greenerp.analytics.collect;

import java.math.BigDecimal;

public record KpiDraft(String metric, String dimension, BigDecimal value, String unit, String note) {

    public static KpiDraft count(String metric, String dimension, long value, String unit) {
        return new KpiDraft(metric, dimension, BigDecimal.valueOf(value), unit, null);
    }
}
