-- ============================================================
-- V9: Phase H & I - Reporting, Notification & Audit Log API Permissions
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('REPORT_READ', 'REPORT', 'READ', 'View dashboard analytics and operational reports', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('REPORT_EXPORT', 'REPORT', 'EXPORT', 'Export reports to CSV/Excel', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('NOTIFICATION_READ', 'NOTIFICATION', 'READ', 'View own notifications and unread count', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('NOTIFICATION_MANAGE', 'NOTIFICATION', 'MANAGE', 'Mark notifications read or hidden', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('AUDIT_READ', 'AUDIT', 'READ', 'View all system audit logs', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('AUDIT_READ_SCOPED', 'AUDIT', 'READ_SCOPED', 'View operational audit logs within management scope', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'ADMIN'
  AND p.resource IN ('REPORT', 'NOTIFICATION', 'AUDIT');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('REPORT_READ', 'REPORT_EXPORT', 'NOTIFICATION_READ', 'NOTIFICATION_MANAGE', 'AUDIT_READ_SCOPED')
WHERE r.code = 'MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('REPORT_READ', 'NOTIFICATION_READ', 'NOTIFICATION_MANAGE')
WHERE r.code IN ('WAREHOUSE_MANAGER', 'INVENTORY_CLERK');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('NOTIFICATION_READ', 'NOTIFICATION_MANAGE')
WHERE r.code IN ('WAREHOUSE_STAFF', 'PURCHASING_STAFF', 'SALES_STAFF');

CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    module VARCHAR(50) NOT NULL,
    reference_type VARCHAR(50) NULL,
    reference_id BIGINT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at DATETIME(6) NULL,
    hidden BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (recipient_user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_notifications_recipient ON notifications (recipient_user_id, hidden, is_read, created_at);
