package com.greenerp.core.order;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> findForUpdate(@Param("id") Long id);

    // Une séquence peut laisser des trous si la transaction est annulée : acceptable sans facturation légale.
    @Query(value = "select nextval('customer_order_number_seq')", nativeQuery = true)
    long nextNumber();

    Page<CustomerOrder> findByStatus(OrderStatus status, Pageable pageable);

    boolean existsByCustomerIdAndStatusIn(Long customerId, Collection<OrderStatus> statuses);

    long countByStatusIn(Collection<OrderStatus> statuses);

    @Query("select o.status, count(o) from CustomerOrder o "
            + "where o.createdAt >= :from and o.createdAt < :to group by o.status")
    List<Object[]> countCreatedByStatus(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select distinct o from CustomerOrder o join fetch o.lines l join fetch l.product "
            + "where o.status = :status and o.deliveredAt >= :from and o.deliveredAt < :to")
    List<CustomerOrder> findByStatusDeliveredBetween(
            @Param("status") OrderStatus status, @Param("from") Instant from, @Param("to") Instant to);
}
