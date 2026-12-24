package com.iscms.backend.masterdata.category.repository;

import com.iscms.backend.masterdata.category.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CategoryRepository extends JpaRepository<Category, Long>, JpaSpecificationExecutor<Category> {
    boolean existsByCodeIgnoreCase(String code);
}
