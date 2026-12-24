package com.iscms.backend.warehouse.repository;

import com.iscms.backend.warehouse.entity.UserWarehouse;
import com.iscms.backend.warehouse.entity.UserWarehouseId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserWarehouseRepository extends JpaRepository<UserWarehouse, UserWarehouseId> {

    @Query("SELECT uw.id.warehouseId FROM UserWarehouse uw WHERE uw.id.userId = :userId")
    List<Long> findWarehouseIdsByUserId(@Param("userId") Long userId);

    @Query("SELECT uw.id.userId FROM UserWarehouse uw WHERE uw.id.warehouseId = :warehouseId")
    List<Long> findUserIdsByWarehouseId(@Param("warehouseId") Long warehouseId);

    void deleteByIdWarehouseId(Long warehouseId);
}
