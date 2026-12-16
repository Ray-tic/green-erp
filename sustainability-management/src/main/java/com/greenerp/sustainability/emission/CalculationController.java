package com.greenerp.sustainability.emission;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/emission-calculations")
public class CalculationController {

    private final EmissionService emissionService;

    public CalculationController(EmissionService emissionService) {
        this.emissionService = emissionService;
    }

    @GetMapping
    public List<CalculationDtos.Response> history(
            @RequestParam EmissionSourceType sourceType, @RequestParam Long sourceId) {
        return emissionService.history(sourceType, sourceId);
    }

    @PostMapping("/recalculate-missing")
    public CalculationDtos.RecalculationResult recalculateMissing() {
        return emissionService.recalculateMissing();
    }
}
