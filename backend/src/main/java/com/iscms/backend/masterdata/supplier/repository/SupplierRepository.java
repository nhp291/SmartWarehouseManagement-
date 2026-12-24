package com.iscms.backend.masterdata.supplier.repository;

import com.iscms.backend.masterdata.supplier.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SupplierRepository extends JpaRepository<Supplier, Long>, JpaSpecificationExecutor<Supplier> {
    boolean existsByCodeIgnoreCase(String code);
}
