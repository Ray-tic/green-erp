package com.greenerp.sustainability.resource;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResourceTypeRepository extends JpaRepository<ResourceType, Long> {

    List<ResourceType> findAllByOrderByCodeAsc();

    Optional<ResourceType> findByCode(String code);

    boolean existsByCode(String code);
}
