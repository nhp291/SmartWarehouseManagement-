package com.iscms.backend.inventory.stocktake.entity;

import com.iscms.backend.common.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "stocktakes")
@NoArgsConstructor
public class Stocktake extends BaseEntity {

    @Column(name = "stocktake_number", nullable = false, unique = true, length = 50)
    private String stocktakeNumber;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private StocktakeStatus status = StocktakeStatus.DRAFT;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "completed_by", length = 100)
    private String completedBy;

    @OneToMany(mappedBy = "stocktake", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<StocktakeItem> items = new ArrayList<>();

    public void replaceItems(List<StocktakeItem> newItems) {
        items.clear();
        for (StocktakeItem item : newItems) {
            item.setStocktake(this);
            items.add(item);
        }
    }
}
