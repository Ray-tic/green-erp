package com.greenerp.core.location;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface LocationMovementRepository
        extends JpaRepository<LocationMovement, Long>, JpaSpecificationExecutor<LocationMovement> {
}
