package com.greenerp.sustainability.common;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class SpecificationFilters {

    private SpecificationFilters() {
    }

    public static <T> Specification<T> period(LocalDate from, LocalDate to, String site) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (from != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.<LocalDate>get("periodStart"), from));
            }
            if (to != null) {
                predicates.add(builder.lessThanOrEqualTo(root.<LocalDate>get("periodStart"), to));
            }
            if (site != null && !site.isBlank()) {
                predicates.add(builder.equal(builder.lower(root.<String>get("site")), site.trim().toLowerCase(Locale.ROOT)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
