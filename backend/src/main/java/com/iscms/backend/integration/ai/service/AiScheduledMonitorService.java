package com.iscms.backend.integration.ai.service;

import com.iscms.backend.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Proactive scheduled AI monitor that checks critical stock risks and expiring lots daily
 * and dispatches in-app notifications to warehouse managers & executives.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AiScheduledMonitorService {

    private final NamedParameterJdbcTemplate jdbc;
    private final NotificationService notificationService;

    @Value("${iscms.ai.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    @Scheduled(cron = "${iscms.ai.scheduler.cron:0 0 7 * * *}")
    public void runDailyProactiveAlertDigest() {
        if (!schedulerEnabled) {
            return;
        }
        try {
            MapSqlParameterSource empty = new MapSqlParameterSource();
            Long criticalAlerts = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN' AND severity IN ('CRITICAL', 'HIGH')",
                    empty, Long.class
            );
            Long expiringSoon = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM stock_balances WHERE quantity_on_hand > 0 AND expiry_date IS NOT NULL AND DATEDIFF(expiry_date, CURDATE()) <= 14",
                    empty, Long.class
            );
            long crit = criticalAlerts != null ? criticalAlerts : 0L;
            long exp = expiringSoon != null ? expiringSoon : 0L;
            if (crit > 0 || exp > 0) {
                String msg = String.format(
                        "Giám sát AI tự động phát hiện %d cảnh báo tồn kho nghiêm trọng đang mở và %d lô hàng sắp hết hạn trong 14 ngày tới.",
                        crit, exp
                );
                notificationService.sendToRoles(
                        List.of("ADMIN", "MANAGER", "WAREHOUSE_MANAGER"),
                        "Cảnh báo AI tồn kho định kỳ",
                        msg,
                        "AI",
                        "AI_DIGEST",
                        null
                );
                log.info("Dispatched proactive AI daily digest: criticalAlerts={}, expiringSoon={}", crit, exp);
            }
        } catch (Exception ex) {
            log.warn("Proactive AI scheduled monitor skipped due to error: {}", ex.getMessage());
        }
    }
}
