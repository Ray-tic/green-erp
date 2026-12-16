package com.greenerp.sustainability.purchase;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/purchase-emissions")
public class PurchaseEmissionController {

    private final PurchaseEmissionRepository repository;

    public PurchaseEmissionController(PurchaseEmissionRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<PurchaseEmissionDtos.Response> list(
            @RequestParam(required = false) String productReference,
            @RequestParam(required = false) PurchaseEmissionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Specification<PurchaseEmission> filter = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (productReference != null && !productReference.isBlank()) {
                predicates.add(builder.equal(root.get("productReference"), productReference.trim()));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (from != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.<LocalDate>get("receivedOn"), from));
            }
            if (to != null) {
                predicates.add(builder.lessThanOrEqualTo(root.<LocalDate>get("receivedOn"), to));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return repository.findAll(filter, Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(PurchaseEmissionDtos.Response::from)
                .toList();
    }
}
