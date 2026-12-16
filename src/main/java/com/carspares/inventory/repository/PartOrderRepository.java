package com.carspares.inventory.repository;

import com.carspares.inventory.model.PartOrder;
import com.carspares.inventory.model.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PartOrderRepository extends JpaRepository<PartOrder, Long> {
    List<PartOrder> findAllByOrderByCreatedAtDesc();
    List<PartOrder> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    long countByCustomerId(Long customerId);
    long countByStatus(OrderStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PartOrder o where o.id = :id")
    Optional<PartOrder> findByIdForUpdate(@Param("id") Long id);
}
