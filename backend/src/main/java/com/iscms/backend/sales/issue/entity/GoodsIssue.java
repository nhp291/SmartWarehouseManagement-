package com.iscms.backend.sales.issue.entity;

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
@Table(name = "goods_issues")
@NoArgsConstructor
public class GoodsIssue extends BaseEntity {

    @Column(name = "issue_number", nullable = false, unique = true, length = 50)
    private String issueNumber;

    @Column(name = "sales_order_id", nullable = false)
    private Long salesOrderId;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private GoodsIssueStatus status = GoodsIssueStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 30)
    private DeliveryStatus deliveryStatus = DeliveryStatus.PREPARING;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "prepared_by", length = 100)
    private String preparedBy;

    @Column(name = "submitted_by", length = 100)
    private String submittedBy;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "confirmed_by", length = 100)
    private String confirmedBy;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @OneToMany(mappedBy = "goodsIssue", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<GoodsIssueItem> items = new ArrayList<>();

    public void replaceItems(List<GoodsIssueItem> newItems) {
        items.clear();
        for (GoodsIssueItem item : newItems) {
            item.setGoodsIssue(this);
            items.add(item);
        }
    }
}
