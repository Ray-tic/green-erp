package com.greenerp.core.invoice;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findForUpdate(@Param("id") Long id);

    // Les trous de numérotation dus à une transaction annulée devront être traités avant tout usage comptable réel.
    @Query(value = "select nextval('invoice_number_seq')", nativeQuery = true)
    long nextNumber();

    Optional<Invoice> findByOrderIdAndStatusNot(Long orderId, InvoiceStatus status);

    Page<Invoice> findByStatus(InvoiceStatus status, Pageable pageable);

    boolean existsByCustomerIdAndStatus(Long customerId, InvoiceStatus status);

    long countByStatus(InvoiceStatus status);

    long countByStatusAndDueOnBefore(InvoiceStatus status, LocalDate date);

    @Query("select i.currency, sum(i.totalAmount), count(i) from Invoice i "
            + "where i.issuedOn >= :from and i.issuedOn <= :to and i.status <> :excluded group by i.currency")
    List<Object[]> totalsIssuedBetween(
            @Param("from") LocalDate from, @Param("to") LocalDate to, @Param("excluded") InvoiceStatus excluded);

    @Query("select i.currency, sum(i.totalAmount), count(i) from Invoice i "
            + "where i.status = :status and i.paidAt >= :from and i.paidAt < :to group by i.currency")
    List<Object[]> totalsPaidBetween(
            @Param("status") InvoiceStatus status, @Param("from") Instant from, @Param("to") Instant to);

    @Query("select i.currency, sum(i.totalAmount), count(i) from Invoice i where i.status = :status group by i.currency")
    List<Object[]> totalsByStatus(@Param("status") InvoiceStatus status);
}
