package com.iscms.backend.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class TestDatabaseCleaner {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public void resetNonBootstrapData() {
        jdbcTemplate.update("DELETE FROM ai_messages");
        jdbcTemplate.update("DELETE FROM ai_conversations");
        jdbcTemplate.update("DELETE FROM ai_inventory_alerts");
        jdbcTemplate.update("DELETE FROM ai_recommendations");
        jdbcTemplate.update("DELETE FROM notifications");
        jdbcTemplate.update("DELETE FROM audit_logs");
        jdbcTemplate.update("DELETE FROM stock_transfer_items");
        jdbcTemplate.update("DELETE FROM stock_transfers");
        jdbcTemplate.update("DELETE FROM stock_adjustment_items");
        jdbcTemplate.update("DELETE FROM stock_adjustments");
        jdbcTemplate.update("DELETE FROM stocktake_items");
        jdbcTemplate.update("DELETE FROM stocktakes");
        jdbcTemplate.update("DELETE FROM goods_issue_items");
        jdbcTemplate.update("DELETE FROM goods_issues");
        jdbcTemplate.update("DELETE FROM sales_order_items");
        jdbcTemplate.update("DELETE FROM sales_orders");
        jdbcTemplate.update("DELETE FROM goods_receipt_items");
        jdbcTemplate.update("DELETE FROM goods_receipts");
        jdbcTemplate.update("DELETE FROM purchase_order_history");
        jdbcTemplate.update("DELETE FROM purchase_order_items");
        jdbcTemplate.update("DELETE FROM purchase_orders");
        jdbcTemplate.update("DELETE FROM stock_movements");
        jdbcTemplate.update("DELETE FROM stock_balances");
        jdbcTemplate.update("DELETE FROM password_reset_tokens");
        jdbcTemplate.update("DELETE FROM refresh_tokens");
        jdbcTemplate.update("DELETE FROM user_warehouses");
        jdbcTemplate.update("DELETE FROM warehouse_locations");
        jdbcTemplate.update("DELETE FROM warehouses");
        jdbcTemplate.update("DELETE FROM products");
        jdbcTemplate.update("DELETE FROM categories");
        jdbcTemplate.update("DELETE FROM units");
        jdbcTemplate.update("DELETE FROM suppliers");
        jdbcTemplate.update("DELETE FROM customers");
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id IN (SELECT id FROM users WHERE username <> 'testadmin')");
        jdbcTemplate.update("DELETE FROM users WHERE username <> 'testadmin'");
        jdbcTemplate.update(
                "UPDATE users SET status = 'ACTIVE', failed_login_attempts = 0, last_failed_login_at = NULL, locked_until = NULL WHERE username = 'testadmin'"
        );
        jdbcTemplate.update("DELETE FROM role_permissions WHERE role_id IN (SELECT id FROM roles WHERE is_system = FALSE)");
        jdbcTemplate.update("DELETE FROM roles WHERE is_system = FALSE");
    }
}
