-- ============================================================
-- V11: Phase K - Complete AI Conversations, Messages & Alerts
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('AI_ALERT_MANAGE', 'AI', 'ALERT_MANAGE', 'Acknowledge, resolve, or dismiss AI inventory alerts', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code = 'AI_ALERT_MANAGE'
WHERE r.code IN ('ADMIN', 'MANAGER', 'WAREHOUSE_MANAGER');

CREATE TABLE ai_conversations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    warehouse_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_ai_conversations PRIMARY KEY (id),
    CONSTRAINT fk_ai_conv_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ai_conv_user_updated ON ai_conversations (user_id, updated_at);

CREATE TABLE ai_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    intent VARCHAR(40) NULL,
    used_scopes VARCHAR(255) NULL,
    denied_scopes VARCHAR(255) NULL,
    metadata_json MEDIUMTEXT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_ai_messages PRIMARY KEY (id),
    CONSTRAINT fk_ai_msg_conv FOREIGN KEY (conversation_id) REFERENCES ai_conversations (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ai_msg_conv_created ON ai_messages (conversation_id, created_at);

CREATE TABLE ai_inventory_alerts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    sku VARCHAR(64) NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    warehouse_id BIGINT NOT NULL,
    warehouse_name VARCHAR(150) NOT NULL,
    alert_type VARCHAR(40) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    actual_value DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    expected_value DECIMAL(15, 3) NULL,
    description VARCHAR(1000) NOT NULL,
    recommendation VARCHAR(1000) NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    handled_by VARCHAR(100) NULL,
    handled_at DATETIME(6) NULL,
    detected_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_ai_inventory_alerts PRIMARY KEY (id),
    CONSTRAINT fk_ai_alert_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_alert_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ai_alerts_filter ON ai_inventory_alerts (status, severity, alert_type, warehouse_id, detected_at);
CREATE INDEX idx_ai_alerts_prod_wh ON ai_inventory_alerts (product_id, warehouse_id);
