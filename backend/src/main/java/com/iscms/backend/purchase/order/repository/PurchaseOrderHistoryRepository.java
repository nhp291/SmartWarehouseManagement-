package com.iscms.backend.purchase.order.repository;

import com.iscms.backend.purchase.order.entity.PurchaseOrderHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseOrderHistoryRepository extends JpaRepository<PurchaseOrderHistory, Long> {
    List<PurchaseOrderHistory> findByPurchaseOrderIdOrderByActedAtAsc(Long purchaseOrderId);
}
