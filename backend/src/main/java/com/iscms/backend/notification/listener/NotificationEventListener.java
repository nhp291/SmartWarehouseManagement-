package com.iscms.backend.notification.listener;

import com.iscms.backend.common.event.WorkflowNotificationEvent;
import com.iscms.backend.inventory.event.LowStockAlertEvent;
import com.iscms.backend.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationService notificationService;

    @EventListener
    public void onWorkflowNotification(WorkflowNotificationEvent event) {
        if (event.targetUserId() != null) {
            notificationService.sendToUser(
                    event.targetUserId(),
                    event.title(),
                    event.message(),
                    event.module(),
                    event.referenceType(),
                    event.referenceId()
            );
        }
        if (event.targetRoleCodes() != null && !event.targetRoleCodes().isEmpty()) {
            notificationService.sendToRoles(
                    event.targetRoleCodes(),
                    event.title(),
                    event.message(),
                    event.module(),
                    event.referenceType(),
                    event.referenceId()
            );
        }
    }

    @EventListener
    public void onLowStockAlert(LowStockAlertEvent event) {
        notificationService.sendToRoles(
                Set.of("WAREHOUSE_MANAGER", "PURCHASING_STAFF", "MANAGER"),
                "Low Stock Alert: " + event.productSku(),
                "Product '" + event.productName() + "' (" + event.productSku() + ") in warehouse #"
                        + event.warehouseId() + " dropped to " + event.currentQuantity()
                        + " (min: " + event.minStockLevel() + ").",
                "INVENTORY",
                "PRODUCT",
                event.productId()
        );
    }
}
