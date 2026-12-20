package com.greenerp.procurement.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.greenerp.procurement.offer.DataQuality;
import com.greenerp.procurement.order.OrderStatus;
import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.supplier.Supplier;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SupplierScorerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

    private final SupplierScorer scorer = new SupplierScorer(new EvaluationProperties(0.4, 0.4, 0.2, 1.0, 0.6, 0.3));

    @Test
    void supplierWithoutAnyDataHasNoScoreAndEveryCriterionIsMissing() {
        EvaluationDtos.Evaluation evaluation = scorer.score(supplier(), List.of(), Map.of(), List.of(), TODAY);

        assertThat(evaluation.overallScore()).isNull();
        assertThat(evaluation.missingCriteria()).containsExactly(
                SupplierScorer.PUNCTUALITY, SupplierScorer.QUALITY, SupplierScorer.ENVIRONMENTAL_DATA_RELIABILITY);
        assertThat(evaluation.criteria()).allSatisfy(criterion -> assertThat(criterion.score()).isNull());
    }

    @Test
    void punctualityComparesTheLastReceptionWithTheExpectedDate() {
        PurchaseOrder onTime = received(1L, LocalDate.of(2026, 12, 10));
        PurchaseOrder late = received(2L, LocalDate.of(2026, 12, 10));
        Map<Long, Instant> lastReceptions = Map.of(1L, at(LocalDate.of(2026, 12, 9)), 2L, at(LocalDate.of(2026, 12, 14)));

        EvaluationDtos.Evaluation evaluation = scorer.score(supplier(), List.of(onTime, late), lastReceptions, List.of(), TODAY);

        assertThat(criterion(evaluation, SupplierScorer.PUNCTUALITY).score()).isEqualByComparingTo("50.0");
        assertThat(evaluation.counts().ordersOnTime()).isEqualTo(1);
        assertThat(evaluation.counts().ordersLate()).isEqualTo(1);
        assertThat(evaluation.counts().averageDelayDays()).isEqualByComparingTo("4.0");
    }

    @Test
    void openOrderPastItsExpectedDateCountsAsLate() {
        PurchaseOrder open = order(3L, OrderStatus.SENT, LocalDate.of(2026, 12, 15));

        EvaluationDtos.Evaluation evaluation = scorer.score(supplier(), List.of(open), Map.of(), List.of(), TODAY);

        assertThat(criterion(evaluation, SupplierScorer.PUNCTUALITY).score()).isEqualByComparingTo("0.0");
        assertThat(evaluation.counts().averageDelayDays()).isEqualByComparingTo("5.0");
    }

    @Test
    void openOrderNotYetDueIsNotEvaluated() {
        PurchaseOrder open = order(3L, OrderStatus.SENT, LocalDate.of(2026, 12, 25));

        EvaluationDtos.Evaluation evaluation = scorer.score(supplier(), List.of(open), Map.of(), List.of(), TODAY);

        assertThat(criterion(evaluation, SupplierScorer.PUNCTUALITY).score()).isNull();
        assertThat(evaluation.missingCriteria()).contains(SupplierScorer.PUNCTUALITY);
    }

    @Test
    void qualityMapsTheAverageRatingToAHundredPointScale() {
        EvaluationDtos.Evaluation evaluation =
                scorer.score(supplier(), List.of(), Map.of(), List.of(rating(5), rating(3)), TODAY);

        assertThat(evaluation.counts().averageRating()).isEqualByComparingTo("4.0");
        assertThat(criterion(evaluation, SupplierScorer.QUALITY).score()).isEqualByComparingTo("75.0");
    }

    @Test
    void environmentalCriterionRewardsReliableDataAndIgnoresOrdersWithoutData() {
        PurchaseOrder verified = order(1L, OrderStatus.SENT, null);
        verified.setCo2ePerUnitKg(new BigDecimal("0.4"));
        verified.setDataQuality(DataQuality.VERIFIED);
        PurchaseOrder declared = order(2L, OrderStatus.SENT, null);
        declared.setCo2ePerUnitKg(new BigDecimal("1.2"));
        declared.setDataQuality(DataQuality.DECLARED);
        PurchaseOrder unknown = order(3L, OrderStatus.SENT, null);

        EvaluationDtos.Evaluation evaluation =
                scorer.score(supplier(), List.of(verified, declared, unknown), Map.of(), List.of(), TODAY);

        assertThat(criterion(evaluation, SupplierScorer.ENVIRONMENTAL_DATA_RELIABILITY).score()).isEqualByComparingTo("65.0");
        assertThat(evaluation.counts().ordersWithEnvironmentalData()).isEqualTo(2);
        assertThat(evaluation.counts().ordersWithoutEnvironmentalData()).isEqualTo(1);
    }

    @Test
    void overallScoreRenormalizesTheWeightsOfTheAvailableCriteria() {
        PurchaseOrder onTime = received(1L, LocalDate.of(2026, 12, 10));
        PurchaseOrder late = received(2L, LocalDate.of(2026, 12, 10));
        Map<Long, Instant> lastReceptions = Map.of(1L, at(LocalDate.of(2026, 12, 9)), 2L, at(LocalDate.of(2026, 12, 14)));

        EvaluationDtos.Evaluation evaluation = scorer.score(
                supplier(), List.of(onTime, late), lastReceptions, List.of(rating(5), rating(3)), TODAY);

        assertThat(evaluation.overallScore()).isEqualByComparingTo("62.5");
        assertThat(evaluation.missingCriteria()).containsExactly(SupplierScorer.ENVIRONMENTAL_DATA_RELIABILITY);
    }

    @Test
    void zeroWeightDisablesTheCriterion() {
        SupplierScorer withoutQuality = new SupplierScorer(new EvaluationProperties(0.5, 0.0, 0.5, 1.0, 0.6, 0.3));

        EvaluationDtos.Evaluation evaluation = withoutQuality.score(supplier(), List.of(), Map.of(), List.of(rating(5)), TODAY);

        assertThat(evaluation.criteria()).extracting(EvaluationDtos.Criterion::code)
                .containsExactly(SupplierScorer.PUNCTUALITY, SupplierScorer.ENVIRONMENTAL_DATA_RELIABILITY);
    }

    @Test
    void cancelledAndUnsentOrdersAreNotCountedAsEngaged() {
        PurchaseOrder cancelled = order(1L, OrderStatus.CANCELLED, null);
        PurchaseOrder created = order(2L, OrderStatus.CREATED, null);

        EvaluationDtos.Evaluation evaluation = scorer.score(supplier(), List.of(cancelled, created), Map.of(), List.of(), TODAY);

        assertThat(evaluation.counts().ordersEngaged()).isZero();
        assertThat(evaluation.counts().ordersCancelled()).isEqualTo(1);
    }

    private static EvaluationDtos.Criterion criterion(EvaluationDtos.Evaluation evaluation, String code) {
        return evaluation.criteria().stream().filter(criterion -> criterion.code().equals(code)).findFirst().orElseThrow();
    }

    private static Instant at(LocalDate date) {
        return date.atTime(12, 0).toInstant(ZoneOffset.UTC);
    }

    private static Supplier supplier() {
        Supplier supplier = new Supplier();
        supplier.setId(2L);
        supplier.setName("Fournisseur test");
        return supplier;
    }

    private static PurchaseOrder received(Long id, LocalDate expected) {
        return order(id, OrderStatus.RECEIVED, expected);
    }

    private static PurchaseOrder order(Long id, OrderStatus status, LocalDate expected) {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(id);
        order.setStatus(status);
        order.setExpectedDeliveryOn(expected);
        return order;
    }

    private static SupplierRating rating(int value) {
        SupplierRating rating = new SupplierRating();
        rating.setRating(value);
        return rating;
    }
}
