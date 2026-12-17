package com.greenerp.sustainability.threshold;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/alerts")
public class AlertController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    @GetMapping
    public List<ThresholdDtos.AlertResponse> list(@RequestParam(required = false) AlertStatus status) {
        return service.list(status);
    }

    @PatchMapping("/{id}/acknowledge")
    public ThresholdDtos.AlertResponse acknowledge(
            @PathVariable Long id, @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return service.acknowledge(id, user);
    }
}
