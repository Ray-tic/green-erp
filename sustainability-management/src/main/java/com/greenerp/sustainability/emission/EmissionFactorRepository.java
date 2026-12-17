package com.greenerp.sustainability.emission;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmissionFactorRepository extends JpaRepository<EmissionFactor, Long> {

    List<EmissionFactor> findAllByOrderByActivityTypeAscSubjectCodeAscValidFromDesc();

    boolean existsByActivityTypeAndSubjectCodeAndValidFrom(
            ActivityType activityType, String subjectCode, LocalDate validFrom);

    @Query("""
            select f from EmissionFactor f
            where f.activityType = :activityType
              and f.subjectCode = :subjectCode
              and f.validFrom <= :date
              and (f.validTo is null or f.validTo >= :date)
            order by f.validFrom desc
            """)
    List<EmissionFactor> findApplicable(
            @Param("activityType") ActivityType activityType,
            @Param("subjectCode") String subjectCode,
            @Param("date") LocalDate date);
}
