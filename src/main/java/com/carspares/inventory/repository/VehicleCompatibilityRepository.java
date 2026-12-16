package com.carspares.inventory.repository;

import com.carspares.inventory.model.VehicleCompatibility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VehicleCompatibilityRepository extends JpaRepository<VehicleCompatibility, Long> {
    List<VehicleCompatibility> findAllByOrderByMakeAscModelAscYearFromAsc();
    List<VehicleCompatibility> findByPartIdOrderByMakeAscModelAscYearFromAsc(Long partId);
}
