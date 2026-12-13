package com.iscms.backend.inventory.stocktake.repository;

import com.iscms.backend.inventory.stocktake.entity.Stocktake;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface StocktakeRepository extends JpaRepository<Stocktake, Long>, JpaSpecificationExecutor<Stocktake> {
    @EntityGraph(attributePaths = "items")
    Optional<Stocktake> findWithItemsById(Long id);
}
