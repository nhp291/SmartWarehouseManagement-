-- ============================================================
-- V10: Phase J - AI Integration Permissions & Recommendation Storage
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('AI_FORECAST_READ', 'AI', 'FORECAST_READ', 'Run and view AI demand forecasting (7/14/30 days)', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('AI_REORDER_READ', 'AI', 'REORDER_READ', 'View AI smart reorder recommendations', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('AI_ANOMALY_READ', 'AI', 'ANOMALY_READ', 'Run and view AI inventory anomaly detection', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('AI_ASSISTANT_ASK', 'AI', 'ASSISTANT_ASK', 'Query AI Assistant within user RBAC permissions', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code IN ('ADMIN', 'MANAGER', 'WAREHOUSE_MANAGER')
  AND p.resource = 'AI';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('AI_FORECAST_READ', 'AI_REORDER_READ', 'AI_ASSISTANT_ASK')
WHERE r.code = 'PURCHASING_STAFF';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('AI_FORECAST_READ', 'AI_ASSISTANT_ASK')
WHERE r.code = 'SALES_STAFF';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('AI_ANOMALY_READ', 'AI_ASSISTANT_ASK')
WHERE r.code = 'INVENTORY_CLERK';

CREATE TABLE ai_recommendations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recommendation_type VARCHAR(30) NOT NULL,
    product_id BIGINT NULL,
    warehouse_id BIGINT NULL,
    horizon_days INT NULL,
    predicted_demand DECIMAL(15, 3) NULL,
    recommended_qty DECIMAL(15, 3) NULL,
    confidence_score DECIMAL(5, 2) NULL,
    payload_json TEXT NOT NULL,
    requested_by VARCHAR(100) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_ai_recommendations PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ai_rec_type_created ON ai_recommendations (recommendation_type, created_at);
