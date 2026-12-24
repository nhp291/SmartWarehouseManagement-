package com.iscms.backend.warehouse.entity;

import com.iscms.backend.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "warehouse_locations")
@NoArgsConstructor
public class WarehouseLocation extends BaseEntity {

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "zone", length = 50)
    private String zone;

    @Column(name = "aisle", length = 50)
    private String aisle;

    @Column(name = "rack", length = 50)
    private String rack;

    @Column(name = "bin", length = 50)
    private String bin;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WarehouseStatus status = WarehouseStatus.ACTIVE;
}
