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
