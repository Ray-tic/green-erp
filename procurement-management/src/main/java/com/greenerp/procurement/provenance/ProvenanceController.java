package com.greenerp.procurement.provenance;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProvenanceController {

    private final ProvenanceService provenanceService;

    public ProvenanceController(ProvenanceService provenanceService) {
        this.provenanceService = provenanceService;
    }

    @GetMapping("/products/{productId}/provenance")
    public ProvenanceDtos.Provenance provenance(@PathVariable Long productId) {
        return provenanceService.provenance(productId);
    }
}
