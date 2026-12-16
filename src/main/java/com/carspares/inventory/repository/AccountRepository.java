package com.carspares.inventory.repository;

import com.carspares.inventory.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<Account> findAllByOrderByCreatedAtDesc();
    long countByRole(com.carspares.inventory.model.AccountRole role);
}
