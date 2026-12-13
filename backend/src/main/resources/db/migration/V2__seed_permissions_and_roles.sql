-- ============================================================
-- V2: Seed default permissions and system roles
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('USER_READ', 'USER', 'READ', 'View user accounts and details', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('USER_CREATE', 'USER', 'CREATE', 'Create new user accounts', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('USER_UPDATE', 'USER', 'UPDATE', 'Update user profile information', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('USER_LOCK', 'USER', 'LOCK', 'Activate, deactivate, or lock user accounts', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('USER_ROLE_ASSIGN', 'USER', 'ROLE_ASSIGN', 'Assign or update roles for a user', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('USER_RESET_PASSWORD', 'USER', 'RESET_PASSWORD', 'Reset password for a user account', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ROLE_READ', 'ROLE', 'READ', 'View roles and assigned permissions', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ROLE_MANAGE', 'ROLE', 'MANAGE', 'Create, update, delete roles and assign permissions', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PERMISSION_READ', 'PERMISSION', 'READ', 'View available system permissions', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT INTO roles (code, name, description, is_system, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('ADMIN', 'System Administrator', 'Full system administration and access control', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('WAREHOUSE_MANAGER', 'Warehouse Manager', 'Oversees warehouse operations, stocktake, and approvals', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('WAREHOUSE_STAFF', 'Warehouse Staff', 'Handles receiving, putaway, picking, and stock movements', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PURCHASER', 'Purchaser', 'Manages suppliers and purchase orders', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SALES', 'Sales', 'Manages customers and sales orders', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ACCOUNTANT', 'Accountant', 'Reviews inventory valuation, purchasing, and financial reports', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('VIEWER', 'Viewer', 'Read-only access to operational views and dashboards', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'ADMIN';
