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
