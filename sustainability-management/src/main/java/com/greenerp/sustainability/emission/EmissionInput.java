package com.greenerp.sustainability.emission;

import com.greenerp.sustainability.common.DataQuality;
import java.math.BigDecimal;
import java.time.LocalDate;

public record EmissionInput(
        EmissionSourceType sourceType,
        Long sourceId,
        ActivityType activityType,
        String subjectCode,
        BigDecimal quantity,
        String unit,
        DataQuality dataQuality,
        LocalDate referenceDate) {
}
