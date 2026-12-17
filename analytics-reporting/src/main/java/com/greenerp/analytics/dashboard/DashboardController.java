package com.greenerp.analytics.dashboard;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class DashboardController {

    private final DashboardService dashboardService;
    private final KpiHistoryService historyService;

    public DashboardController(DashboardService dashboardService, KpiHistoryService historyService) {
        this.dashboardService = dashboardService;
        this.historyService = historyService;
    }

    @GetMapping("/dashboard")
    public DashboardDtos.Dashboard dashboard() {
        return dashboardService.build();
    }

    @GetMapping("/kpis/history")
    public List<DashboardDtos.HistoryPoint> history(
            @RequestParam String metric,
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return historyService.history(metric, dimension, from, to);
    }
}
