package com.greenerp.procurement.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.greenerp.procurement.AbstractIntegrationTest;
import com.greenerp.procurement.supplier.Supplier;
import com.greenerp.procurement.supplier.SupplierRepository;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class SupplierRatingIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private SupplierRepository supplierRepository;
    @Autowired
    private SupplierRatingRepository ratingRepository;
    @Autowired
    private SupplierEvaluationService evaluationService;

    private Supplier supplier;

    @BeforeEach
    void setUp() {
        supplier = new Supplier();
        supplier.setName("Fournisseur " + UUID.randomUUID().toString().substring(0, 8));
        supplier.setCountry("Tunisie");
        supplierRepository.save(supplier);
    }

    @Test
    void ratingsAreStoredAndReadBackFromTheSmallintColumn() {
        evaluationService.addRating(supplier.getId(), new EvaluationDtos.RatingRequest(null, 4, "Conforme"), "tester");

        var ratings = evaluationService.listRatings(supplier.getId());

        assertThat(ratings).hasSize(1);
        assertThat(ratings.get(0).rating()).isEqualTo(4);
        assertThat(ratings.get(0).comment()).isEqualTo("Conforme");
    }

    @Test
    void evaluationRenormalizesOverTheCriteriaThatHaveData() {
        evaluationService.addRating(supplier.getId(), new EvaluationDtos.RatingRequest(null, 4, null), "tester");

        EvaluationDtos.Evaluation evaluation = evaluationService.evaluate(supplier.getId());

        assertThat(evaluation.overallScore()).isEqualByComparingTo("75.0");
        assertThat(evaluation.missingCriteria())
                .containsExactly(SupplierScorer.PUNCTUALITY, SupplierScorer.ENVIRONMENTAL_DATA_RELIABILITY);
    }

    @Test
    void supplierWithoutAnyDataHasNoScore() {
        assertThat(evaluationService.evaluate(supplier.getId()).overallScore()).isNull();
    }

    @Test
    void databaseRejectsARatingOutsideOneToFive() {
        SupplierRating rating = new SupplierRating();
        rating.setSupplier(supplier);
        rating.setRating(9);
        rating.setRatedBy("tester");

        assertThatThrownBy(() -> ratingRepository.saveAndFlush(rating)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
