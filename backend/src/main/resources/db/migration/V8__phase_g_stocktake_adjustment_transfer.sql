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
