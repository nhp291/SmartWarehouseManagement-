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
