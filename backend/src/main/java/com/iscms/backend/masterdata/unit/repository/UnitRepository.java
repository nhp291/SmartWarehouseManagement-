package com.iscms.backend.masterdata.unit.repository;

import com.iscms.backend.masterdata.unit.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UnitRepository extends JpaRepository<Unit, Long>, JpaSpecificationExecutor<Unit> {
    boolean existsByCodeIgnoreCase(String code);
}
