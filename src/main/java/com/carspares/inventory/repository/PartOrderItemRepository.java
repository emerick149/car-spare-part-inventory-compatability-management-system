package com.carspares.inventory.repository;

import com.carspares.inventory.model.PartOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartOrderItemRepository extends JpaRepository<PartOrderItem, Long> {
    boolean existsByPartId(Long partId);
}
