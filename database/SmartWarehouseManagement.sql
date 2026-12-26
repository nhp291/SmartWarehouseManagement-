
CREATE DATABASE IF NOT EXISTS iscms_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE iscms_db;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- Drop all 38 tables in safe reverse dependency order
DROP TABLE IF EXISTS ai_inventory_alerts;
DROP TABLE IF EXISTS ai_messages;
DROP TABLE IF EXISTS ai_conversations;
DROP TABLE IF EXISTS ai_recommendations;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS stock_transfer_items;
DROP TABLE IF EXISTS stock_transfers;
DROP TABLE IF EXISTS stock_adjustment_items;
DROP TABLE IF EXISTS stock_adjustments;
DROP TABLE IF EXISTS stocktake_items;
DROP TABLE IF EXISTS stocktakes;
DROP TABLE IF EXISTS goods_issue_items;
DROP TABLE IF EXISTS goods_issues;
DROP TABLE IF EXISTS sales_order_items;
DROP TABLE IF EXISTS sales_orders;
DROP TABLE IF EXISTS goods_receipt_items;
DROP TABLE IF EXISTS goods_receipts;
DROP TABLE IF EXISTS purchase_order_history;
DROP TABLE IF EXISTS purchase_order_items;
DROP TABLE IF EXISTS purchase_orders;
DROP TABLE IF EXISTS stock_movements;
DROP TABLE IF EXISTS stock_balances;
DROP TABLE IF EXISTS user_warehouses;
DROP TABLE IF EXISTS warehouse_locations;
DROP TABLE IF EXISTS warehouses;
DROP TABLE IF EXISTS customers;
DROP TABLE IF EXISTS suppliers;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS units;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS audit_logs;
DROP TABLE IF EXISTS password_reset_tokens;
DROP TABLE IF EXISTS refresh_tokens;
DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS role_permissions;
DROP TABLE IF EXISTS roles;
DROP TABLE IF EXISTS permissions;

SET FOREIGN_KEY_CHECKS = 1;


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V1__init_auth_rbac_audit.sql
-- ----------------------------------------------------------------------------
-- ============================================================
-- V1: Auth, RBAC, and Audit schema
-- Engine: InnoDB | Charset: utf8mb4_unicode_ci
-- ============================================================

CREATE TABLE permissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(100) NOT NULL,
    resource VARCHAR(50) NOT NULL,
    action VARCHAR(50) NOT NULL,
    description VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_permissions PRIMARY KEY (id),
    CONSTRAINT uk_permissions_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_permissions_resource ON permissions (resource);

CREATE TABLE roles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_roles PRIMARY KEY (id),
    CONSTRAINT uk_roles_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE role_permissions (
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    CONSTRAINT pk_role_permissions PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(30) NULL,
    status VARCHAR(20) NOT NULL,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    last_failed_login_at DATETIME(6) NULL,
    locked_until DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_users_status ON users (status);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE refresh_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    family_id VARCHAR(36) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at DATETIME(6) NULL,
    replaced_by_token_hash VARCHAR(64) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);

CREATE TABLE audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_type VARCHAR(80) NOT NULL,
    actor_user_id BIGINT NULL,
    actor_username VARCHAR(100) NULL,
    target_type VARCHAR(50) NULL,
    target_id VARCHAR(100) NULL,
    status VARCHAR(20) NOT NULL,
    detail VARCHAR(500) NULL,
    ip_address VARCHAR(64) NULL,
    trace_id VARCHAR(64) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_audit_logs PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_audit_logs_event_type ON audit_logs (event_type);
CREATE INDEX idx_audit_logs_actor_user_id ON audit_logs (actor_user_id);
CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at);


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V2__seed_permissions_and_roles.sql
-- ----------------------------------------------------------------------------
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


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V3__phase_b_auth_rbac_audit_extensions.sql
-- ----------------------------------------------------------------------------
-- ============================================================
-- V3: Phase B - Align 7 system roles, password reset tokens,
-- session metadata on refresh_tokens, and audit_logs extensions
-- ============================================================

-- 1. Ensure the 7 standard Prompt 4 roles exist
INSERT INTO roles (code, name, description, is_system, created_at, created_by, updated_at, updated_by, version)
SELECT 'MANAGER', 'Manager', 'Operational approval and oversight manager', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'MANAGER');

INSERT INTO roles (code, name, description, is_system, created_at, created_by, updated_at, updated_by, version)
SELECT 'PURCHASING_STAFF', 'Purchasing Staff', 'Creates and submits purchase orders', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'PURCHASING_STAFF');

INSERT INTO roles (code, name, description, is_system, created_at, created_by, updated_at, updated_by, version)
SELECT 'SALES_STAFF', 'Sales Staff', 'Creates and submits sales orders', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'SALES_STAFF');

INSERT INTO roles (code, name, description, is_system, created_at, created_by, updated_at, updated_by, version)
SELECT 'INVENTORY_CLERK', 'Inventory Clerk', 'Manages stocktakes and inventory checks', TRUE, UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'INVENTORY_CLERK');

-- 2. Migrate any legacy user_roles mappings before removing legacy roles
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT ur.user_id, r_new.id
FROM user_roles ur
JOIN roles r_old ON ur.role_id = r_old.id
JOIN roles r_new ON r_new.code = 'PURCHASING_STAFF'
WHERE r_old.code = 'PURCHASER';

INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT ur.user_id, r_new.id
FROM user_roles ur
JOIN roles r_old ON ur.role_id = r_old.id
JOIN roles r_new ON r_new.code = 'SALES_STAFF'
WHERE r_old.code = 'SALES';

DELETE ur FROM user_roles ur
JOIN roles r ON ur.role_id = r.id
WHERE r.code IN ('PURCHASER', 'SALES', 'ACCOUNTANT', 'VIEWER');

DELETE rp FROM role_permissions rp
JOIN roles r ON rp.role_id = r.id
WHERE r.code IN ('PURCHASER', 'SALES', 'ACCOUNTANT', 'VIEWER');

DELETE FROM roles
WHERE code IN ('PURCHASER', 'SALES', 'ACCOUNTANT', 'VIEWER');

-- 3. Password reset tokens (SHA-256 hashed)
CREATE TABLE password_reset_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    used_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_password_reset_tokens PRIMARY KEY (id),
    CONSTRAINT uk_password_reset_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens (user_id);

-- 4. Session metadata on refresh_tokens
ALTER TABLE refresh_tokens
    ADD COLUMN ip_address VARCHAR(64) NULL AFTER replaced_by_token_hash,
    ADD COLUMN user_agent VARCHAR(255) NULL AFTER ip_address,
    ADD COLUMN last_used_at DATETIME(6) NULL AFTER user_agent;

-- 5. Module and before/after snapshots on audit_logs
ALTER TABLE audit_logs
    ADD COLUMN module VARCHAR(50) NULL AFTER event_type,
    ADD COLUMN old_value TEXT NULL AFTER detail,
    ADD COLUMN new_value TEXT NULL AFTER old_value;

CREATE INDEX idx_audit_logs_module ON audit_logs (module);


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V4__phase_c_masterdata_and_warehouse.sql
-- ----------------------------------------------------------------------------
-- ============================================================
-- V4: Phase C - Master Data & Warehouse Management + Permissions
-- ============================================================

-- 1. Seed Master Data & Warehouse permissions
INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('PRODUCT_READ', 'PRODUCT', 'READ', 'View products and details', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PRODUCT_CREATE', 'PRODUCT', 'CREATE', 'Create new products', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PRODUCT_UPDATE', 'PRODUCT', 'UPDATE', 'Update product details and status', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PRODUCT_DELETE', 'PRODUCT', 'DELETE', 'Delete unreferenced products', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('CATEGORY_READ', 'CATEGORY', 'READ', 'View product categories', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('CATEGORY_MANAGE', 'CATEGORY', 'MANAGE', 'Create, update, and delete categories', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('UNIT_READ', 'UNIT', 'READ', 'View units of measure', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('UNIT_MANAGE', 'UNIT', 'MANAGE', 'Create, update, and delete units of measure', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SUPPLIER_READ', 'SUPPLIER', 'READ', 'View suppliers and history', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SUPPLIER_CREATE', 'SUPPLIER', 'CREATE', 'Create new suppliers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SUPPLIER_UPDATE', 'SUPPLIER', 'UPDATE', 'Update supplier details and status', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SUPPLIER_DELETE', 'SUPPLIER', 'DELETE', 'Delete unreferenced suppliers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('CUSTOMER_READ', 'CUSTOMER', 'READ', 'View customers and sales history', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('CUSTOMER_CREATE', 'CUSTOMER', 'CREATE', 'Create new customers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('CUSTOMER_UPDATE', 'CUSTOMER', 'UPDATE', 'Update customer details and status', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('CUSTOMER_DELETE', 'CUSTOMER', 'DELETE', 'Delete unreferenced customers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('WAREHOUSE_READ', 'WAREHOUSE', 'READ', 'View warehouses and storage locations', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('WAREHOUSE_MANAGE', 'WAREHOUSE', 'MANAGE', 'Create, update, and delete warehouses and locations', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('WAREHOUSE_SCOPE_ASSIGN', 'WAREHOUSE', 'SCOPE_ASSIGN', 'Assign warehouse access scopes to users', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

-- Assign all Phase C permissions to ADMIN
INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'ADMIN'
  AND p.resource IN ('PRODUCT', 'CATEGORY', 'UNIT', 'SUPPLIER', 'CUSTOMER', 'WAREHOUSE');

-- Assign permissions to MANAGER
INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'USER_READ', 'ROLE_READ',
    'PRODUCT_READ', 'PRODUCT_CREATE', 'PRODUCT_UPDATE',
    'CATEGORY_READ', 'CATEGORY_MANAGE',
    'UNIT_READ', 'UNIT_MANAGE',
    'SUPPLIER_READ', 'SUPPLIER_CREATE', 'SUPPLIER_UPDATE',
    'CUSTOMER_READ', 'CUSTOMER_CREATE', 'CUSTOMER_UPDATE',
    'WAREHOUSE_READ', 'WAREHOUSE_MANAGE', 'WAREHOUSE_SCOPE_ASSIGN'
)
WHERE r.code = 'MANAGER';

-- Assign permissions to WAREHOUSE_MANAGER
INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'PRODUCT_READ', 'CATEGORY_READ', 'UNIT_READ', 'SUPPLIER_READ', 'CUSTOMER_READ',
    'WAREHOUSE_READ', 'WAREHOUSE_MANAGE', 'WAREHOUSE_SCOPE_ASSIGN'
)
WHERE r.code = 'WAREHOUSE_MANAGER';

-- Assign read permissions to operational staff roles
INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('PRODUCT_READ', 'CATEGORY_READ', 'UNIT_READ', 'WAREHOUSE_READ')
WHERE r.code IN ('WAREHOUSE_STAFF', 'INVENTORY_CLERK');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'PRODUCT_READ', 'CATEGORY_READ', 'UNIT_READ', 'WAREHOUSE_READ',
    'SUPPLIER_READ', 'SUPPLIER_CREATE', 'SUPPLIER_UPDATE'
)
WHERE r.code = 'PURCHASING_STAFF';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'PRODUCT_READ', 'CATEGORY_READ', 'UNIT_READ', 'WAREHOUSE_READ',
    'CUSTOMER_READ', 'CUSTOMER_CREATE', 'CUSTOMER_UPDATE'
)
WHERE r.code = 'SALES_STAFF';

-- 2. Master Data tables
CREATE TABLE categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_categories PRIMARY KEY (id),
    CONSTRAINT uk_categories_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE units (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_units PRIMARY KEY (id),
    CONSTRAINT uk_units_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sku VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT NULL,
    image_url VARCHAR(500) NULL,
    category_id BIGINT NOT NULL,
    unit_id BIGINT NOT NULL,
    purchase_price DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    selling_price DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    min_stock_level DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    track_expiry BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_products PRIMARY KEY (id),
    CONSTRAINT uk_products_sku UNIQUE (sku),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT,
    CONSTRAINT fk_products_unit FOREIGN KEY (unit_id) REFERENCES units (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_products_category_id ON products (category_id);
CREATE INDEX idx_products_status ON products (status);
CREATE INDEX idx_products_name ON products (name);

CREATE TABLE suppliers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(200) NOT NULL,
    contact_name VARCHAR(150) NULL,
    phone VARCHAR(30) NULL,
    email VARCHAR(150) NULL,
    address VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_suppliers PRIMARY KEY (id),
    CONSTRAINT uk_suppliers_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_suppliers_status ON suppliers (status);

CREATE TABLE customers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(200) NOT NULL,
    contact_name VARCHAR(150) NULL,
    phone VARCHAR(30) NULL,
    email VARCHAR(150) NULL,
    address VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_customers PRIMARY KEY (id),
    CONSTRAINT uk_customers_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_customers_status ON customers (status);

-- 3. Warehouse & Scope tables
CREATE TABLE warehouses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    address VARCHAR(500) NULL,
    manager_user_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_warehouses PRIMARY KEY (id),
    CONSTRAINT uk_warehouses_code UNIQUE (code),
    CONSTRAINT fk_warehouses_manager FOREIGN KEY (manager_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_warehouses_status ON warehouses (status);

CREATE TABLE warehouse_locations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    warehouse_id BIGINT NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    zone VARCHAR(50) NULL,
    aisle VARCHAR(50) NULL,
    rack VARCHAR(50) NULL,
    bin VARCHAR(50) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_warehouse_locations PRIMARY KEY (id),
    CONSTRAINT uk_warehouse_locations_wh_code UNIQUE (warehouse_id, code),
    CONSTRAINT fk_warehouse_locations_wh FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_warehouses (
    user_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    CONSTRAINT pk_user_warehouses PRIMARY KEY (user_id, warehouse_id),
    CONSTRAINT fk_user_warehouses_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_warehouses_wh FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V5__phase_d_inventory.sql
-- ----------------------------------------------------------------------------
-- ============================================================
-- V5: Phase D - Inventory Balances & Immutable Stock Movements
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('INVENTORY_READ', 'INVENTORY', 'READ', 'View stock balances, availability, expiring items, and movements', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('INVENTORY_VALUATION_READ', 'INVENTORY', 'VALUATION_READ', 'View inventory financial valuation', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code IN ('ADMIN', 'MANAGER', 'WAREHOUSE_MANAGER')
  AND p.code IN ('INVENTORY_READ', 'INVENTORY_VALUATION_READ');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code = 'INVENTORY_READ'
WHERE r.code IN ('WAREHOUSE_STAFF', 'INVENTORY_CLERK', 'PURCHASING_STAFF', 'SALES_STAFF');

CREATE TABLE stock_balances (
    id BIGINT NOT NULL AUTO_INCREMENT,
    balance_key VARCHAR(120) NOT NULL,
    product_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    location_id BIGINT NULL,
    lot_number VARCHAR(64) NOT NULL DEFAULT '',
    expiry_date DATE NULL,
    quantity_on_hand DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    quantity_reserved DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    quantity_in_transit DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    average_unit_cost DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    last_movement_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_stock_balances PRIMARY KEY (id),
    CONSTRAINT uk_stock_balances_key UNIQUE (balance_key),
    CONSTRAINT fk_stock_balances_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_balances_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_balances_location FOREIGN KEY (location_id) REFERENCES warehouse_locations (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_stock_balances_product ON stock_balances (product_id);
CREATE INDEX idx_stock_balances_warehouse ON stock_balances (warehouse_id);
CREATE INDEX idx_stock_balances_expiry ON stock_balances (expiry_date);

CREATE TABLE stock_movements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    movement_code VARCHAR(64) NOT NULL,
    product_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    location_id BIGINT NULL,
    movement_type VARCHAR(30) NOT NULL,
    reference_type VARCHAR(40) NOT NULL,
    reference_id BIGINT NOT NULL,
    reference_line_id BIGINT NULL,
    reference_code VARCHAR(64) NOT NULL,
    lot_number VARCHAR(64) NULL,
    expiry_date DATE NULL,
    quantity_delta DECIMAL(15, 3) NOT NULL,
    unit_cost DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    balance_before DECIMAL(15, 3) NOT NULL,
    balance_after DECIMAL(15, 3) NOT NULL,
    reason VARCHAR(500) NULL,
    performed_by VARCHAR(100) NOT NULL,
    movement_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_stock_movements PRIMARY KEY (id),
    CONSTRAINT uk_stock_movements_code UNIQUE (movement_code),
    CONSTRAINT uk_stock_movements_idempotency UNIQUE (reference_type, reference_id, reference_line_id, movement_type),
    CONSTRAINT fk_stock_movements_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_location FOREIGN KEY (location_id) REFERENCES warehouse_locations (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_stock_movements_prod_wh ON stock_movements (product_id, warehouse_id);
CREATE INDEX idx_stock_movements_ref ON stock_movements (reference_type, reference_id);
CREATE INDEX idx_stock_movements_at ON stock_movements (movement_at);


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V6__phase_e_purchase_and_receipt.sql
-- ----------------------------------------------------------------------------
-- ============================================================
-- V6: Phase E - Purchase Orders & Goods Receipts
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('PURCHASE_READ', 'PURCHASE', 'READ', 'View purchase orders and approval history', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PURCHASE_CREATE', 'PURCHASE', 'CREATE', 'Create and edit draft purchase orders', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PURCHASE_SUBMIT', 'PURCHASE', 'SUBMIT', 'Submit purchase orders for approval', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PURCHASE_APPROVE', 'PURCHASE', 'APPROVE', 'Approve or reject pending purchase orders', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('PURCHASE_CANCEL', 'PURCHASE', 'CANCEL', 'Cancel purchase orders', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('RECEIPT_READ', 'RECEIPT', 'READ', 'View goods receipts', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('RECEIPT_CREATE', 'RECEIPT', 'CREATE', 'Create draft goods receipts from approved purchase orders', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('RECEIPT_SUBMIT', 'RECEIPT', 'SUBMIT', 'Submit goods receipts for manager confirmation', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('RECEIPT_CONFIRM', 'RECEIPT', 'CONFIRM', 'Confirm goods receipts and update inventory', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('RECEIPT_CANCEL', 'RECEIPT', 'CANCEL', 'Cancel draft or pending goods receipts', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'ADMIN'
  AND p.resource IN ('PURCHASE', 'RECEIPT');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('PURCHASE_READ', 'PURCHASE_APPROVE', 'PURCHASE_CANCEL', 'RECEIPT_READ')
WHERE r.code = 'MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('PURCHASE_READ', 'PURCHASE_CREATE', 'PURCHASE_SUBMIT', 'PURCHASE_CANCEL', 'RECEIPT_READ')
WHERE r.code = 'PURCHASING_STAFF';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('PURCHASE_READ', 'RECEIPT_READ', 'RECEIPT_CREATE', 'RECEIPT_SUBMIT', 'RECEIPT_CONFIRM', 'RECEIPT_CANCEL')
WHERE r.code = 'WAREHOUSE_MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('PURCHASE_READ', 'RECEIPT_READ', 'RECEIPT_CREATE', 'RECEIPT_SUBMIT')
WHERE r.code = 'WAREHOUSE_STAFF';

CREATE TABLE purchase_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    po_number VARCHAR(50) NOT NULL,
    supplier_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    order_date DATE NOT NULL,
    expected_date DATE NULL,
    status VARCHAR(30) NOT NULL,
    total_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    notes VARCHAR(1000) NULL,
    submitted_by VARCHAR(100) NULL,
    submitted_at DATETIME(6) NULL,
    approved_by VARCHAR(100) NULL,
    approved_at DATETIME(6) NULL,
    rejection_reason VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_purchase_orders PRIMARY KEY (id),
    CONSTRAINT uk_purchase_orders_number UNIQUE (po_number),
    CONSTRAINT fk_po_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_po_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_po_supplier ON purchase_orders (supplier_id);
CREATE INDEX idx_po_warehouse ON purchase_orders (warehouse_id);
CREATE INDEX idx_po_status ON purchase_orders (status);

CREATE TABLE purchase_order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    purchase_order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    ordered_quantity DECIMAL(15, 3) NOT NULL,
    received_quantity DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    unit_price DECIMAL(15, 2) NOT NULL,
    line_total DECIMAL(15, 2) NOT NULL,
    CONSTRAINT pk_purchase_order_items PRIMARY KEY (id),
    CONSTRAINT fk_poi_po FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_poi_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE purchase_order_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    purchase_order_id BIGINT NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor_username VARCHAR(100) NOT NULL,
    comment VARCHAR(500) NULL,
    acted_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_purchase_order_history PRIMARY KEY (id),
    CONSTRAINT fk_poh_po FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE goods_receipts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    receipt_number VARCHAR(50) NOT NULL,
    purchase_order_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    notes VARCHAR(1000) NULL,
    received_by VARCHAR(100) NULL,
    submitted_by VARCHAR(100) NULL,
    submitted_at DATETIME(6) NULL,
    confirmed_by VARCHAR(100) NULL,
    confirmed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_goods_receipts PRIMARY KEY (id),
    CONSTRAINT uk_goods_receipts_number UNIQUE (receipt_number),
    CONSTRAINT fk_gr_po FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gr_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_gr_po ON goods_receipts (purchase_order_id);
CREATE INDEX idx_gr_warehouse ON goods_receipts (warehouse_id);
CREATE INDEX idx_gr_status ON goods_receipts (status);

CREATE TABLE goods_receipt_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    goods_receipt_id BIGINT NOT NULL,
    po_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    location_id BIGINT NULL,
    lot_number VARCHAR(64) NULL,
    expiry_date DATE NULL,
    expected_quantity DECIMAL(15, 3) NOT NULL,
    received_quantity DECIMAL(15, 3) NOT NULL,
    shortage_quantity DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    damaged_quantity DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    unit_cost DECIMAL(15, 2) NOT NULL,
    condition_notes VARCHAR(500) NULL,
    CONSTRAINT pk_goods_receipt_items PRIMARY KEY (id),
    CONSTRAINT fk_gri_gr FOREIGN KEY (goods_receipt_id) REFERENCES goods_receipts (id) ON DELETE CASCADE,
    CONSTRAINT fk_gri_poi FOREIGN KEY (po_item_id) REFERENCES purchase_order_items (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gri_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gri_location FOREIGN KEY (location_id) REFERENCES warehouse_locations (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V7__phase_f_sales_and_issue.sql
-- ----------------------------------------------------------------------------
-- ============================================================
-- V7: Phase F - Sales Orders (with Stock Reservation) & Goods Issues
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('SALES_READ', 'SALES', 'READ', 'View sales orders and delivery status', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SALES_CREATE', 'SALES', 'CREATE', 'Create and edit draft sales orders', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SALES_SUBMIT', 'SALES', 'SUBMIT', 'Submit sales orders for approval', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SALES_APPROVE', 'SALES', 'APPROVE', 'Approve or reject pending sales orders and reserve stock', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('SALES_CANCEL', 'SALES', 'CANCEL', 'Cancel sales orders and release reserved stock', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ISSUE_READ', 'ISSUE', 'READ', 'View goods issues', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ISSUE_CREATE', 'ISSUE', 'CREATE', 'Create draft goods issues from approved sales orders', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ISSUE_SUBMIT', 'ISSUE', 'SUBMIT', 'Submit goods issues for warehouse manager confirmation', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ISSUE_CONFIRM', 'ISSUE', 'CONFIRM', 'Confirm goods issues and deduct inventory', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ISSUE_CANCEL', 'ISSUE', 'CANCEL', 'Cancel draft or pending goods issues', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'ADMIN'
  AND p.resource IN ('SALES', 'ISSUE');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('SALES_READ', 'SALES_APPROVE', 'SALES_CANCEL', 'ISSUE_READ')
WHERE r.code = 'MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('SALES_READ', 'SALES_CREATE', 'SALES_SUBMIT', 'SALES_CANCEL', 'ISSUE_READ')
WHERE r.code = 'SALES_STAFF';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('SALES_READ', 'ISSUE_READ', 'ISSUE_CREATE', 'ISSUE_SUBMIT', 'ISSUE_CONFIRM', 'ISSUE_CANCEL')
WHERE r.code = 'WAREHOUSE_MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('SALES_READ', 'ISSUE_READ', 'ISSUE_CREATE', 'ISSUE_SUBMIT')
WHERE r.code = 'WAREHOUSE_STAFF';

CREATE TABLE sales_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    so_number VARCHAR(50) NOT NULL,
    customer_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    order_date DATE NOT NULL,
    requested_delivery_date DATE NULL,
    status VARCHAR(30) NOT NULL,
    total_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    notes VARCHAR(1000) NULL,
    submitted_by VARCHAR(100) NULL,
    submitted_at DATETIME(6) NULL,
    approved_by VARCHAR(100) NULL,
    approved_at DATETIME(6) NULL,
    rejection_reason VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_sales_orders PRIMARY KEY (id),
    CONSTRAINT uk_sales_orders_number UNIQUE (so_number),
    CONSTRAINT fk_so_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_so_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_so_customer ON sales_orders (customer_id);
CREATE INDEX idx_so_warehouse ON sales_orders (warehouse_id);
CREATE INDEX idx_so_status ON sales_orders (status);

CREATE TABLE sales_order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    ordered_quantity DECIMAL(15, 3) NOT NULL,
    issued_quantity DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    unit_price DECIMAL(15, 2) NOT NULL,
    line_total DECIMAL(15, 2) NOT NULL,
    CONSTRAINT pk_sales_order_items PRIMARY KEY (id),
    CONSTRAINT fk_soi_so FOREIGN KEY (sales_order_id) REFERENCES sales_orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_soi_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE goods_issues (
    id BIGINT NOT NULL AUTO_INCREMENT,
    issue_number VARCHAR(50) NOT NULL,
    sales_order_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    delivery_status VARCHAR(30) NOT NULL DEFAULT 'PREPARING',
    notes VARCHAR(1000) NULL,
    prepared_by VARCHAR(100) NULL,
    submitted_by VARCHAR(100) NULL,
    submitted_at DATETIME(6) NULL,
    confirmed_by VARCHAR(100) NULL,
    confirmed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_goods_issues PRIMARY KEY (id),
    CONSTRAINT uk_goods_issues_number UNIQUE (issue_number),
    CONSTRAINT fk_gi_so FOREIGN KEY (sales_order_id) REFERENCES sales_orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gi_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_gi_so ON goods_issues (sales_order_id);
CREATE INDEX idx_gi_warehouse ON goods_issues (warehouse_id);
CREATE INDEX idx_gi_status ON goods_issues (status);

CREATE TABLE goods_issue_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    goods_issue_id BIGINT NOT NULL,
    so_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    location_id BIGINT NULL,
    lot_number VARCHAR(64) NULL,
    requested_quantity DECIMAL(15, 3) NOT NULL,
    issued_quantity DECIMAL(15, 3) NOT NULL,
    unit_price DECIMAL(15, 2) NOT NULL,
    CONSTRAINT pk_goods_issue_items PRIMARY KEY (id),
    CONSTRAINT fk_gii_gi FOREIGN KEY (goods_issue_id) REFERENCES goods_issues (id) ON DELETE CASCADE,
    CONSTRAINT fk_gii_soi FOREIGN KEY (so_item_id) REFERENCES sales_order_items (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gii_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gii_location FOREIGN KEY (location_id) REFERENCES warehouse_locations (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V8__phase_g_stocktake_adjustment_transfer.sql
-- ----------------------------------------------------------------------------
-- ============================================================
-- V8: Phase G - Stocktake, Stock Adjustment & Stock Transfer
-- ============================================================

INSERT INTO permissions (code, resource, action, description, created_at, created_by, updated_at, updated_by, version)
VALUES
    ('STOCKTAKE_READ', 'STOCKTAKE', 'READ', 'View stocktake sessions and variance details', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('STOCKTAKE_MANAGE', 'STOCKTAKE', 'MANAGE', 'Create stocktake sessions and record physical counts', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('STOCKTAKE_COMPLETE', 'STOCKTAKE', 'COMPLETE', 'Complete or cancel stocktake sessions and generate adjustment requests', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ADJUSTMENT_READ', 'ADJUSTMENT', 'READ', 'View stock adjustment requests and history', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ADJUSTMENT_CREATE', 'ADJUSTMENT', 'CREATE', 'Create and submit stock adjustment requests', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ADJUSTMENT_APPROVE', 'ADJUSTMENT', 'APPROVE', 'Approve or reject stock adjustment requests', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('ADJUSTMENT_CONFIRM', 'ADJUSTMENT', 'CONFIRM', 'Confirm approved stock adjustments and post inventory movements', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('TRANSFER_READ', 'TRANSFER', 'READ', 'View inter-warehouse stock transfers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('TRANSFER_CREATE', 'TRANSFER', 'CREATE', 'Create draft stock transfers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('TRANSFER_SUBMIT', 'TRANSFER', 'SUBMIT', 'Submit stock transfers for approval', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('TRANSFER_APPROVE', 'TRANSFER', 'APPROVE', 'Approve or reject stock transfers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('TRANSFER_DISPATCH', 'TRANSFER', 'DISPATCH', 'Dispatch approved stock transfers from source warehouse', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('TRANSFER_RECEIVE', 'TRANSFER', 'RECEIVE', 'Receive in-transit stock transfers at destination warehouse', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0),
    ('TRANSFER_CANCEL', 'TRANSFER', 'CANCEL', 'Cancel un-dispatched stock transfers', UTC_TIMESTAMP(6), 'system', UTC_TIMESTAMP(6), 'system', 0);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'ADMIN'
  AND p.resource IN ('STOCKTAKE', 'ADJUSTMENT', 'TRANSFER');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'STOCKTAKE_READ', 'ADJUSTMENT_READ', 'ADJUSTMENT_APPROVE',
    'TRANSFER_READ', 'TRANSFER_APPROVE', 'TRANSFER_CANCEL'
)
WHERE r.code = 'MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'STOCKTAKE_READ', 'STOCKTAKE_MANAGE', 'STOCKTAKE_COMPLETE',
    'ADJUSTMENT_READ', 'ADJUSTMENT_CREATE', 'ADJUSTMENT_CONFIRM',
    'TRANSFER_READ', 'TRANSFER_CREATE', 'TRANSFER_SUBMIT', 'TRANSFER_DISPATCH', 'TRANSFER_RECEIVE', 'TRANSFER_CANCEL'
)
WHERE r.code = 'WAREHOUSE_MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'STOCKTAKE_READ', 'STOCKTAKE_MANAGE', 'STOCKTAKE_COMPLETE',
    'ADJUSTMENT_READ', 'ADJUSTMENT_CREATE', 'TRANSFER_READ'
)
WHERE r.code = 'INVENTORY_CLERK';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'STOCKTAKE_READ', 'STOCKTAKE_MANAGE', 'ADJUSTMENT_READ',
    'TRANSFER_READ', 'TRANSFER_DISPATCH', 'TRANSFER_RECEIVE'
)
WHERE r.code = 'WAREHOUSE_STAFF';

CREATE TABLE stocktakes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stocktake_number VARCHAR(50) NOT NULL,
    warehouse_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    notes VARCHAR(1000) NULL,
    started_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    completed_by VARCHAR(100) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_stocktakes PRIMARY KEY (id),
    CONSTRAINT uk_stocktakes_number UNIQUE (stocktake_number),
    CONSTRAINT fk_stocktakes_wh FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE stocktake_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stocktake_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    location_id BIGINT NULL,
    system_quantity DECIMAL(15, 3) NOT NULL,
    counted_quantity DECIMAL(15, 3) NULL,
    variance_quantity DECIMAL(15, 3) NULL,
    variance_reason VARCHAR(500) NULL,
    counted_by VARCHAR(100) NULL,
    CONSTRAINT pk_stocktake_items PRIMARY KEY (id),
    CONSTRAINT fk_sti_st FOREIGN KEY (stocktake_id) REFERENCES stocktakes (id) ON DELETE CASCADE,
    CONSTRAINT fk_sti_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sti_location FOREIGN KEY (location_id) REFERENCES warehouse_locations (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE stock_adjustments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    adjustment_number VARCHAR(50) NOT NULL,
    warehouse_id BIGINT NOT NULL,
    stocktake_id BIGINT NULL,
    status VARCHAR(30) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    evidence_note VARCHAR(1000) NULL,
    submitted_by VARCHAR(100) NULL,
    submitted_at DATETIME(6) NULL,
    approved_by VARCHAR(100) NULL,
    approved_at DATETIME(6) NULL,
    rejection_reason VARCHAR(500) NULL,
    confirmed_by VARCHAR(100) NULL,
    confirmed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_stock_adjustments PRIMARY KEY (id),
    CONSTRAINT uk_stock_adjustments_number UNIQUE (adjustment_number),
    CONSTRAINT fk_adj_wh FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_adj_st FOREIGN KEY (stocktake_id) REFERENCES stocktakes (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE stock_adjustment_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    adjustment_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    location_id BIGINT NULL,
    lot_number VARCHAR(64) NULL,
    quantity_delta DECIMAL(15, 3) NOT NULL,
    unit_cost DECIMAL(15, 2) NULL,
    reason VARCHAR(500) NULL,
    CONSTRAINT pk_stock_adjustment_items PRIMARY KEY (id),
    CONSTRAINT fk_adji_adj FOREIGN KEY (adjustment_id) REFERENCES stock_adjustments (id) ON DELETE CASCADE,
    CONSTRAINT fk_adji_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_adji_location FOREIGN KEY (location_id) REFERENCES warehouse_locations (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE stock_transfers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    transfer_number VARCHAR(50) NOT NULL,
    source_warehouse_id BIGINT NOT NULL,
    dest_warehouse_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    notes VARCHAR(1000) NULL,
    submitted_by VARCHAR(100) NULL,
    submitted_at DATETIME(6) NULL,
    approved_by VARCHAR(100) NULL,
    approved_at DATETIME(6) NULL,
    rejection_reason VARCHAR(500) NULL,
    dispatched_by VARCHAR(100) NULL,
    dispatched_at DATETIME(6) NULL,
    received_by VARCHAR(100) NULL,
    received_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_stock_transfers PRIMARY KEY (id),
    CONSTRAINT uk_stock_transfers_number UNIQUE (transfer_number),
    CONSTRAINT fk_tr_src_wh FOREIGN KEY (source_warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_tr_dst_wh FOREIGN KEY (dest_warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE stock_transfer_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    transfer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    source_location_id BIGINT NULL,
    dest_location_id BIGINT NULL,
    lot_number VARCHAR(64) NULL,
    requested_quantity DECIMAL(15, 3) NOT NULL,
    shipped_quantity DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    received_quantity DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    damaged_quantity DECIMAL(15, 3) NOT NULL DEFAULT 0.000,
    CONSTRAINT pk_stock_transfer_items PRIMARY KEY (id),
    CONSTRAINT fk_tri_tr FOREIGN KEY (transfer_id) REFERENCES stock_transfers (id) ON DELETE CASCADE,
    CONSTRAINT fk_tri_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V9__phase_hi_reporting_notification_audit.sql
-- ----------------------------------------------------------------------------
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


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V10__phase_j_ai_integration.sql
-- ----------------------------------------------------------------------------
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


-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V11__phase_k_ai_module_complete.sql
-- ----------------------------------------------------------------------------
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

-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V12__adjust_purchase_permissions_warehouse_manager.sql
-- ----------------------------------------------------------------------------
-- 1. Remove PO mutation permissions from PURCHASING_STAFF
DELETE rp
FROM role_permissions rp
JOIN roles r ON rp.role_id = r.id
JOIN permissions p ON rp.permission_id = p.id
WHERE r.code = 'PURCHASING_STAFF'
  AND p.code IN ('PURCHASE_CREATE', 'PURCHASE_SUBMIT', 'PURCHASE_CANCEL');

-- 2. Grant PURCHASE_CREATE, PURCHASE_SUBMIT, PURCHASE_CANCEL to WAREHOUSE_MANAGER
INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('PURCHASE_CREATE', 'PURCHASE_SUBMIT', 'PURCHASE_CANCEL')
WHERE r.code = 'WAREHOUSE_MANAGER';

-- 3. Guardrail: ensure MANAGER does NOT hold PURCHASE_CREATE or PURCHASE_SUBMIT (Maker-Checker)
DELETE rp
FROM role_permissions rp
JOIN roles r ON rp.role_id = r.id
JOIN permissions p ON rp.permission_id = p.id
WHERE r.code = 'MANAGER'
  AND p.code IN ('PURCHASE_CREATE', 'PURCHASE_SUBMIT');

-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V13__search_fulltext_and_prefix_indexes.sql
-- ----------------------------------------------------------------------------
ALTER TABLE products
    ADD FULLTEXT INDEX ft_products_search (sku, name, description) WITH PARSER ngram;

ALTER TABLE suppliers
    ADD FULLTEXT INDEX ft_suppliers_search (code, name, email, phone) WITH PARSER ngram;

ALTER TABLE customers
    ADD FULLTEXT INDEX ft_customers_search (code, name, email, phone) WITH PARSER ngram;

ALTER TABLE warehouses
    ADD FULLTEXT INDEX ft_warehouses_search (code, name, address) WITH PARSER ngram;

ALTER TABLE users
    ADD FULLTEXT INDEX ft_users_search (username, full_name, email) WITH PARSER ngram;

CREATE INDEX idx_categories_name ON categories (name);
CREATE INDEX idx_units_name ON units (name);
CREATE INDEX idx_suppliers_name ON suppliers (name);
CREATE INDEX idx_customers_name ON customers (name);
CREATE INDEX idx_warehouses_name ON warehouses (name);
CREATE INDEX idx_users_full_name ON users (full_name);
CREATE INDEX idx_audit_logs_actor_username ON audit_logs (actor_username);

-- ----------------------------------------------------------------------------
-- Source: backend/src/main/resources/db/migration/V14__fulltext_ngram_document_numbers.sql
-- ----------------------------------------------------------------------------
ALTER TABLE purchase_orders
    ADD FULLTEXT INDEX ft_po_number (po_number) WITH PARSER ngram;

ALTER TABLE goods_receipts
    ADD FULLTEXT INDEX ft_gr_number (receipt_number) WITH PARSER ngram;

ALTER TABLE sales_orders
    ADD FULLTEXT INDEX ft_so_number (so_number) WITH PARSER ngram;

ALTER TABLE goods_issues
    ADD FULLTEXT INDEX ft_gi_number (issue_number) WITH PARSER ngram;

ALTER TABLE stocktakes
    ADD FULLTEXT INDEX ft_st_number (stocktake_number) WITH PARSER ngram;

ALTER TABLE stock_adjustments
    ADD FULLTEXT INDEX ft_adj_number (adjustment_number) WITH PARSER ngram;

ALTER TABLE stock_transfers
    ADD FULLTEXT INDEX ft_tr_number (transfer_number) WITH PARSER ngram;

ALTER TABLE categories
    ADD FULLTEXT INDEX ft_categories_search (code, name) WITH PARSER ngram;

ALTER TABLE units
    ADD FULLTEXT INDEX ft_units_search (code, name) WITH PARSER ngram;
