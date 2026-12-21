package com.greenerp.analytics.alert;

import java.time.Instant;
import java.util.List;

public final class AlertDtos {

    public static final String CRITICAL = "CRITICAL";
    public static final String WARNING = "WARNING";

    private AlertDtos() {
    }

    public record Alert(String type, String severity, String title, String detail, String source) {
    }

    public record AlertList(Instant generatedAt, List<Alert> alerts, List<String> unavailableSources) {
    }
}
