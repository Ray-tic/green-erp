package com.greenerp.procurement.offer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.greenerp.procurement.request.PurchaseRequest;
import com.greenerp.procurement.supplier.Supplier;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class OfferComparatorTest {

    private final OfferComparator comparator = new OfferComparator();
    private final BigDecimal quantity = new BigDecimal("13");

    @Test
    void offersAreRankedByWeightedScore() {
        SupplierOffer cheapAndGreen = offer(1, "Alpha", "10", 10, "5");
        SupplierOffer fastWithoutEnvironmentData = offer(2, "Bravo", "12", 5, null);
        SupplierOffer cheapestAndSlow = offer(3, "Charlie", "9", 20, "8");

        List<OfferDtos.ComparisonEntry> entries = comparator.compare(
                List.of(cheapAndGreen, fastWithoutEnvironmentData, cheapestAndSlow),
                quantity,
                new OfferDtos.Weights(0.5, 0.3, 0.2));

        assertThat(entries).extracting(entry -> entry.offer().supplierName()).containsExactly("Alpha", "Charlie", "Bravo");
        assertThat(entries).extracting(OfferDtos.ComparisonEntry::rank).containsExactly(1, 2, 3);
        assertThat(entries.get(0).weightedScore()).isEqualTo(0.733, within(0.001));
        assertThat(entries.get(0).totalPrice()).isEqualByComparingTo("130");
    }

    @Test
    void missingEnvironmentDataIsReportedNotScoredAsZero() {
        SupplierOffer withData = offer(1, "Alpha", "10", 10, "5");
        SupplierOffer withoutData = offer(2, "Bravo", "12", 5, null);

        List<OfferDtos.ComparisonEntry> entries = comparator.compare(
                List.of(withData, withoutData), quantity, new OfferDtos.Weights(0.5, 0.3, 0.2));

        OfferDtos.ComparisonEntry bravo = entries.stream()
                .filter(entry -> entry.offer().supplierName().equals("Bravo"))
                .findFirst()
                .orElseThrow();
        assertThat(bravo.environmentScore()).isNull();
        assertThat(bravo.missingCriteria()).containsExactly(OfferComparator.ENVIRONMENT);
        assertThat(bravo.scoredCriteria()).containsExactly(OfferComparator.PRICE, OfferComparator.LEAD_TIME);
    }

    @Test
    void zeroEnvironmentWeightIgnoresTheCriterion() {
        SupplierOffer withData = offer(1, "Alpha", "10", 10, "5");
        SupplierOffer withoutData = offer(2, "Bravo", "12", 5, null);

        List<OfferDtos.ComparisonEntry> entries = comparator.compare(
                List.of(withData, withoutData), quantity, new OfferDtos.Weights(0.5, 0.5, 0));

        assertThat(entries).allSatisfy(entry -> assertThat(entry.missingCriteria()).isEmpty());
    }

    @Test
    void emptyOfferListGivesEmptyComparison() {
        assertThat(comparator.compare(List.of(), quantity, new OfferDtos.Weights(1, 1, 1))).isEmpty();
    }

    private SupplierOffer offer(long id, String supplierName, String unitPrice, int leadTimeDays, String co2ePerUnitKg) {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setName(supplierName);
        PurchaseRequest request = new PurchaseRequest();
        request.setId(1L);

        SupplierOffer offer = new SupplierOffer();
        offer.setId(id);
        offer.setSupplier(supplier);
        offer.setPurchaseRequest(request);
        offer.setUnitPrice(new BigDecimal(unitPrice));
        offer.setCurrency("EUR");
        offer.setLeadTimeDays(leadTimeDays);
        offer.setOriginCountry("Tunisie");
        offer.setTransportMode(TransportMode.ROAD);
        offer.setStatus(OfferStatus.SUBMITTED);
        if (co2ePerUnitKg != null) {
            offer.setCo2ePerUnitKg(new BigDecimal(co2ePerUnitKg));
            offer.setDataQuality(DataQuality.DECLARED);
        }
        return offer;
    }
}
