CREATE DATABASE IF NOT EXISTS SmartWarehouseManagement
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE SmartWarehouseManagement;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS ai_assistant_messages;
DROP TABLE IF EXISTS ai_assistant_conversations;
DROP TABLE IF EXISTS ai_anomalies;
DROP TABLE IF EXISTS ai_reorder_recommendations;
DROP TABLE IF EXISTS ai_forecasts;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS audit_logs;
DROP TABLE IF EXISTS user_sessions;
DROP TABLE IF EXISTS password_reset_tokens;
DROP TABLE IF EXISTS stock_movements;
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
DROP TABLE IF EXISTS purchase_order_items;
DROP TABLE IF EXISTS purchase_orders;
DROP TABLE IF EXISTS approval_records;
DROP TABLE IF EXISTS inventory;
DROP TABLE IF EXISTS warehouse_locations;
DROP TABLE IF EXISTS warehouses;
DROP TABLE IF EXISTS customers;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS suppliers;
DROP TABLE IF EXISTS units;
DROP TABLE IF EXISTS role_permissions;
DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS permissions;
DROP TABLE IF EXISTS roles;
DROP TABLE IF EXISTS users;

SET FOREIGN_KEY_CHECKS = 1;

-- 1. SECURITY / RBAC
CREATE TABLE users (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(50) NOT NULL UNIQUE,
  email VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  full_name VARCHAR(150) NOT NULL,
  phone VARCHAR(30),
  avatar_url VARCHAR(500),
  status ENUM('ACTIVE','INACTIVE','LOCKED','PENDING') NOT NULL DEFAULT 'PENDING',
  failed_login_attempts INT NOT NULL DEFAULT 0,
  locked_until DATETIME NULL,
  last_login_at DATETIME NULL,
  password_changed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted_at DATETIME NULL,
  INDEX idx_users_status(status),
  INDEX idx_users_full_name(full_name)
) ENGINE=InnoDB;

CREATE TABLE roles (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  role_code VARCHAR(50) NOT NULL UNIQUE,
  role_name VARCHAR(100) NOT NULL,
  description VARCHAR(500),
  is_system_role BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE permissions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  permission_code VARCHAR(80) NOT NULL UNIQUE,
  permission_name VARCHAR(150) NOT NULL,
  module VARCHAR(60) NOT NULL,
  description VARCHAR(500),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_permissions_module(module)
) ENGINE=InnoDB;

CREATE TABLE user_roles (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  role_id BIGINT UNSIGNED NOT NULL,
  assigned_by BIGINT UNSIGNED NULL,
  assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_user_role(user_id, role_id),
  CONSTRAINT fk_user_roles_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT fk_user_roles_role FOREIGN KEY(role_id) REFERENCES roles(id),
  CONSTRAINT fk_user_roles_assigner FOREIGN KEY(assigned_by) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE role_permissions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  role_id BIGINT UNSIGNED NOT NULL,
  permission_id BIGINT UNSIGNED NOT NULL,
  granted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_role_permission(role_id, permission_id),
  CONSTRAINT fk_role_permissions_role FOREIGN KEY(role_id) REFERENCES roles(id),
  CONSTRAINT fk_role_permissions_permission FOREIGN KEY(permission_id) REFERENCES permissions(id)
) ENGINE=InnoDB;

CREATE TABLE password_reset_tokens (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  token_hash VARCHAR(255) NOT NULL UNIQUE,
  expires_at DATETIME NOT NULL,
  used_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_reset_user FOREIGN KEY(user_id) REFERENCES users(id),
  INDEX idx_reset_expiry(expires_at)
) ENGINE=InnoDB;

CREATE TABLE user_sessions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  refresh_token_hash VARCHAR(255) NULL,
  ip_address VARCHAR(45),
  user_agent VARCHAR(500),
  expires_at DATETIME NOT NULL,
  revoked_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_sessions_user FOREIGN KEY(user_id) REFERENCES users(id),
  INDEX idx_sessions_user(user_id),
  INDEX idx_sessions_expiry(expires_at)
) ENGINE=InnoDB;

-- 2. MASTER DATA
CREATE TABLE units (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  unit_code VARCHAR(20) NOT NULL UNIQUE,
  unit_name VARCHAR(80) NOT NULL,
  description VARCHAR(255),
  is_active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE categories (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  parent_id BIGINT UNSIGNED NULL,
  category_code VARCHAR(30) NOT NULL UNIQUE,
  category_name VARCHAR(120) NOT NULL,
  description VARCHAR(500),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_categories_parent FOREIGN KEY(parent_id) REFERENCES categories(id)
) ENGINE=InnoDB;

CREATE TABLE suppliers (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  supplier_code VARCHAR(30) NOT NULL UNIQUE,
  supplier_name VARCHAR(180) NOT NULL,
  tax_code VARCHAR(30),
  contact_person VARCHAR(120),
  phone VARCHAR(30),
  email VARCHAR(150),
  address VARCHAR(500),
  payment_terms VARCHAR(150),
  notes TEXT,
  status ENUM('ACTIVE','INACTIVE','BLACKLISTED') NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_suppliers_name(supplier_name)
) ENGINE=InnoDB;

CREATE TABLE customers (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  customer_code VARCHAR(30) NOT NULL UNIQUE,
  customer_name VARCHAR(180) NOT NULL,
  customer_type ENUM('INDIVIDUAL','BUSINESS') NOT NULL DEFAULT 'BUSINESS',
  tax_code VARCHAR(30),
  contact_person VARCHAR(120),
  phone VARCHAR(30),
  email VARCHAR(150),
  address VARCHAR(500),
  notes TEXT,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  created_by BIGINT UNSIGNED NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_customers_creator FOREIGN KEY(created_by) REFERENCES users(id),
  INDEX idx_customers_name(customer_name)
) ENGINE=InnoDB;

CREATE TABLE products (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  category_id BIGINT UNSIGNED NOT NULL,
  unit_id BIGINT UNSIGNED NOT NULL,
  sku VARCHAR(50) NOT NULL UNIQUE,
  barcode VARCHAR(80) UNIQUE,
  product_name VARCHAR(180) NOT NULL,
  description TEXT,
  image_url VARCHAR(500),
  purchase_price DECIMAL(18,2) NOT NULL DEFAULT 0,
  selling_price DECIMAL(18,2) NOT NULL DEFAULT 0,
  min_stock DECIMAL(18,3) NOT NULL DEFAULT 0,
  max_stock DECIMAL(18,3) NULL,
  reorder_point DECIMAL(18,3) NOT NULL DEFAULT 0,
  lead_time_days INT NOT NULL DEFAULT 7,
  weight_kg DECIMAL(12,3),
  status ENUM('ACTIVE','INACTIVE','DISCONTINUED') NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_products_category FOREIGN KEY(category_id) REFERENCES categories(id),
  CONSTRAINT fk_products_unit FOREIGN KEY(unit_id) REFERENCES units(id),
  CONSTRAINT chk_product_prices CHECK(purchase_price >= 0 AND selling_price >= 0),
  CONSTRAINT chk_product_stock CHECK(min_stock >= 0 AND reorder_point >= 0),
  INDEX idx_products_name(product_name),
  INDEX idx_products_category(category_id),
  INDEX idx_products_status(status)
) ENGINE=InnoDB;

-- 3. WAREHOUSES / INVENTORY
CREATE TABLE warehouses (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  warehouse_code VARCHAR(30) NOT NULL UNIQUE,
  warehouse_name VARCHAR(150) NOT NULL,
  address VARCHAR(500),
  phone VARCHAR(30),
  manager_user_id BIGINT UNSIGNED NULL,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_warehouses_manager FOREIGN KEY(manager_user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE warehouse_locations (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  location_code VARCHAR(40) NOT NULL,
  location_name VARCHAR(120),
  description VARCHAR(255),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uq_warehouse_location(warehouse_id, location_code),
  CONSTRAINT fk_locations_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id)
) ENGINE=InnoDB;

CREATE TABLE inventory (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  location_id BIGINT UNSIGNED NULL,
  quantity_on_hand DECIMAL(18,3) NOT NULL DEFAULT 0,
  quantity_reserved DECIMAL(18,3) NOT NULL DEFAULT 0,
  quantity_available DECIMAL(18,3) GENERATED ALWAYS AS (quantity_on_hand - quantity_reserved) STORED,
  average_cost DECIMAL(18,2) NOT NULL DEFAULT 0,
  version BIGINT NOT NULL DEFAULT 0,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uq_inventory_warehouse_product_location(warehouse_id, product_id, location_id),
  CONSTRAINT fk_inventory_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_inventory_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_inventory_location FOREIGN KEY(location_id) REFERENCES warehouse_locations(id),
  CONSTRAINT chk_inventory_nonnegative CHECK(quantity_on_hand >= 0 AND quantity_reserved >= 0 AND quantity_reserved <= quantity_on_hand),
  INDEX idx_inventory_product(product_id)
) ENGINE=InnoDB;

-- 4. APPROVALS
CREATE TABLE approval_records (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  entity_type ENUM('PURCHASE_ORDER','SALES_ORDER','STOCK_ADJUSTMENT','STOCK_TRANSFER') NOT NULL,
  entity_id BIGINT UNSIGNED NOT NULL,
  approval_step INT NOT NULL DEFAULT 1,
  decision ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
  requested_by BIGINT UNSIGNED NOT NULL,
  decided_by BIGINT UNSIGNED NULL,
  requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  decided_at DATETIME NULL,
  comments VARCHAR(1000),
  CONSTRAINT fk_approval_requester FOREIGN KEY(requested_by) REFERENCES users(id),
  CONSTRAINT fk_approval_decider FOREIGN KEY(decided_by) REFERENCES users(id),
  INDEX idx_approval_entity(entity_type, entity_id),
  INDEX idx_approval_decision(decision)
) ENGINE=InnoDB;

-- 5. PURCHASE / RECEIVING
CREATE TABLE purchase_orders (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  po_number VARCHAR(40) NOT NULL UNIQUE,
  supplier_id BIGINT UNSIGNED NOT NULL,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  created_by BIGINT UNSIGNED NOT NULL,
  approved_by BIGINT UNSIGNED NULL,
  order_date DATE NOT NULL,
  expected_delivery_date DATE NULL,
  status ENUM('DRAFT','PENDING','APPROVED','REJECTED','PARTIALLY_RECEIVED','RECEIVED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  subtotal DECIMAL(18,2) NOT NULL DEFAULT 0,
  discount_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  tax_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  total_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  notes TEXT,
  rejection_reason VARCHAR(1000),
  approved_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_po_supplier FOREIGN KEY(supplier_id) REFERENCES suppliers(id),
  CONSTRAINT fk_po_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_po_creator FOREIGN KEY(created_by) REFERENCES users(id),
  CONSTRAINT fk_po_approver FOREIGN KEY(approved_by) REFERENCES users(id),
  CONSTRAINT chk_po_amounts CHECK(subtotal >= 0 AND discount_amount >= 0 AND tax_amount >= 0 AND total_amount >= 0),
  INDEX idx_po_status(status),
  INDEX idx_po_date(order_date)
) ENGINE=InnoDB;

CREATE TABLE purchase_order_items (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  purchase_order_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  ordered_quantity DECIMAL(18,3) NOT NULL,
  received_quantity DECIMAL(18,3) NOT NULL DEFAULT 0,
  unit_price DECIMAL(18,2) NOT NULL,
  discount_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  line_total DECIMAL(18,2) NOT NULL,
  notes VARCHAR(500),
  CONSTRAINT fk_poi_po FOREIGN KEY(purchase_order_id) REFERENCES purchase_orders(id),
  CONSTRAINT fk_poi_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT chk_poi_qty CHECK(ordered_quantity > 0 AND received_quantity >= 0 AND received_quantity <= ordered_quantity),
  INDEX idx_poi_product(product_id)
) ENGINE=InnoDB;

CREATE TABLE goods_receipts (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  receipt_number VARCHAR(40) NOT NULL UNIQUE,
  purchase_order_id BIGINT UNSIGNED NOT NULL,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  received_by BIGINT UNSIGNED NOT NULL,
  confirmed_by BIGINT UNSIGNED NULL,
  receipt_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  status ENUM('DRAFT','PENDING_CONFIRMATION','CONFIRMED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  notes TEXT,
  confirmed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_receipt_po FOREIGN KEY(purchase_order_id) REFERENCES purchase_orders(id),
  CONSTRAINT fk_receipt_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_receipt_receiver FOREIGN KEY(received_by) REFERENCES users(id),
  CONSTRAINT fk_receipt_confirmer FOREIGN KEY(confirmed_by) REFERENCES users(id),
  INDEX idx_receipts_date(receipt_date),
  INDEX idx_receipts_status(status)
) ENGINE=InnoDB;

CREATE TABLE goods_receipt_items (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  goods_receipt_id BIGINT UNSIGNED NOT NULL,
  purchase_order_item_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  location_id BIGINT UNSIGNED NULL,
  expected_quantity DECIMAL(18,3) NOT NULL,
  received_quantity DECIMAL(18,3) NOT NULL,
  damaged_quantity DECIMAL(18,3) NOT NULL DEFAULT 0,
  accepted_quantity DECIMAL(18,3) NOT NULL,
  unit_cost DECIMAL(18,2) NOT NULL,
  notes VARCHAR(500),
  CONSTRAINT fk_gri_receipt FOREIGN KEY(goods_receipt_id) REFERENCES goods_receipts(id),
  CONSTRAINT fk_gri_poi FOREIGN KEY(purchase_order_item_id) REFERENCES purchase_order_items(id),
  CONSTRAINT fk_gri_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_gri_location FOREIGN KEY(location_id) REFERENCES warehouse_locations(id),
  CONSTRAINT chk_gri_qty CHECK(received_quantity >= 0 AND damaged_quantity >= 0 AND accepted_quantity >= 0 AND accepted_quantity <= received_quantity),
  INDEX idx_gri_product(product_id)
) ENGINE=InnoDB;

-- 6. SALES / ISSUING
CREATE TABLE sales_orders (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  so_number VARCHAR(40) NOT NULL UNIQUE,
  customer_id BIGINT UNSIGNED NOT NULL,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  created_by BIGINT UNSIGNED NOT NULL,
  approved_by BIGINT UNSIGNED NULL,
  order_date DATE NOT NULL,
  required_delivery_date DATE NULL,
  status ENUM('DRAFT','PENDING','APPROVED','REJECTED','PROCESSING','SHIPPED','COMPLETED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  subtotal DECIMAL(18,2) NOT NULL DEFAULT 0,
  discount_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  tax_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  total_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  shipping_address VARCHAR(500),
  notes TEXT,
  rejection_reason VARCHAR(1000),
  approved_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_so_customer FOREIGN KEY(customer_id) REFERENCES customers(id),
  CONSTRAINT fk_so_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_so_creator FOREIGN KEY(created_by) REFERENCES users(id),
  CONSTRAINT fk_so_approver FOREIGN KEY(approved_by) REFERENCES users(id),
  CONSTRAINT chk_so_amounts CHECK(subtotal >= 0 AND discount_amount >= 0 AND tax_amount >= 0 AND total_amount >= 0),
  INDEX idx_so_status(status),
  INDEX idx_so_date(order_date)
) ENGINE=InnoDB;

CREATE TABLE sales_order_items (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  sales_order_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  ordered_quantity DECIMAL(18,3) NOT NULL,
  issued_quantity DECIMAL(18,3) NOT NULL DEFAULT 0,
  unit_price DECIMAL(18,2) NOT NULL,
  discount_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  line_total DECIMAL(18,2) NOT NULL,
  notes VARCHAR(500),
  CONSTRAINT fk_soi_so FOREIGN KEY(sales_order_id) REFERENCES sales_orders(id),
  CONSTRAINT fk_soi_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT chk_soi_qty CHECK(ordered_quantity > 0 AND issued_quantity >= 0 AND issued_quantity <= ordered_quantity),
  INDEX idx_soi_product(product_id)
) ENGINE=InnoDB;

CREATE TABLE goods_issues (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  issue_number VARCHAR(40) NOT NULL UNIQUE,
  sales_order_id BIGINT UNSIGNED NOT NULL,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  prepared_by BIGINT UNSIGNED NOT NULL,
  confirmed_by BIGINT UNSIGNED NULL,
  issue_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  status ENUM('DRAFT','PENDING_CONFIRMATION','CONFIRMED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  carrier VARCHAR(120),
  tracking_number VARCHAR(120),
  notes TEXT,
  confirmed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_issue_so FOREIGN KEY(sales_order_id) REFERENCES sales_orders(id),
  CONSTRAINT fk_issue_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_issue_preparer FOREIGN KEY(prepared_by) REFERENCES users(id),
  CONSTRAINT fk_issue_confirmer FOREIGN KEY(confirmed_by) REFERENCES users(id),
  INDEX idx_issues_date(issue_date),
  INDEX idx_issues_status(status)
) ENGINE=InnoDB;

CREATE TABLE goods_issue_items (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  goods_issue_id BIGINT UNSIGNED NOT NULL,
  sales_order_item_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  location_id BIGINT UNSIGNED NULL,
  issued_quantity DECIMAL(18,3) NOT NULL,
  unit_cost DECIMAL(18,2) NOT NULL DEFAULT 0,
  notes VARCHAR(500),
  CONSTRAINT fk_gii_issue FOREIGN KEY(goods_issue_id) REFERENCES goods_issues(id),
  CONSTRAINT fk_gii_soi FOREIGN KEY(sales_order_item_id) REFERENCES sales_order_items(id),
  CONSTRAINT fk_gii_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_gii_location FOREIGN KEY(location_id) REFERENCES warehouse_locations(id),
  CONSTRAINT chk_gii_qty CHECK(issued_quantity > 0),
  INDEX idx_gii_product(product_id)
) ENGINE=InnoDB;

-- 7. STOCKTAKE / ADJUSTMENT / TRANSFER
CREATE TABLE stocktakes (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  stocktake_number VARCHAR(40) NOT NULL UNIQUE,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  created_by BIGINT UNSIGNED NOT NULL,
  approved_by BIGINT UNSIGNED NULL,
  stocktake_date DATE NOT NULL,
  status ENUM('DRAFT','IN_PROGRESS','PENDING_APPROVAL','APPROVED','REJECTED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  notes TEXT,
  completed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_stocktake_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_stocktake_creator FOREIGN KEY(created_by) REFERENCES users(id),
  CONSTRAINT fk_stocktake_approver FOREIGN KEY(approved_by) REFERENCES users(id),
  INDEX idx_stocktakes_status(status)
) ENGINE=InnoDB;

CREATE TABLE stocktake_items (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  stocktake_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  system_quantity DECIMAL(18,3) NOT NULL,
  counted_quantity DECIMAL(18,3) NULL,
  variance_quantity DECIMAL(18,3) GENERATED ALWAYS AS (IFNULL(counted_quantity,0) - system_quantity) STORED,
  counted_by BIGINT UNSIGNED NULL,
  counted_at DATETIME NULL,
  notes VARCHAR(500),
  UNIQUE KEY uq_stocktake_product(stocktake_id, product_id),
  CONSTRAINT fk_sti_stocktake FOREIGN KEY(stocktake_id) REFERENCES stocktakes(id),
  CONSTRAINT fk_sti_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_sti_counter FOREIGN KEY(counted_by) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE stock_adjustments (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  adjustment_number VARCHAR(40) NOT NULL UNIQUE,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  requested_by BIGINT UNSIGNED NOT NULL,
  approved_by BIGINT UNSIGNED NULL,
  adjustment_type ENUM('INCREASE','DECREASE','CORRECTION') NOT NULL,
  reason VARCHAR(500) NOT NULL,
  status ENUM('DRAFT','PENDING','APPROVED','REJECTED','APPLIED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  approved_at DATETIME NULL,
  applied_at DATETIME NULL,
  CONSTRAINT fk_adjust_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_adjust_requester FOREIGN KEY(requested_by) REFERENCES users(id),
  CONSTRAINT fk_adjust_approver FOREIGN KEY(approved_by) REFERENCES users(id),
  INDEX idx_adjust_status(status)
) ENGINE=InnoDB;

CREATE TABLE stock_adjustment_items (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  adjustment_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  quantity_delta DECIMAL(18,3) NOT NULL,
  unit_cost DECIMAL(18,2) NOT NULL DEFAULT 0,
  notes VARCHAR(500),
  CONSTRAINT fk_sai_adjustment FOREIGN KEY(adjustment_id) REFERENCES stock_adjustments(id),
  CONSTRAINT fk_sai_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT chk_sai_delta CHECK(quantity_delta <> 0)
) ENGINE=InnoDB;

CREATE TABLE stock_transfers (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  transfer_number VARCHAR(40) NOT NULL UNIQUE,
  source_warehouse_id BIGINT UNSIGNED NOT NULL,
  destination_warehouse_id BIGINT UNSIGNED NOT NULL,
  requested_by BIGINT UNSIGNED NOT NULL,
  approved_by BIGINT UNSIGNED NULL,
  status ENUM('DRAFT','PENDING','APPROVED','IN_TRANSIT','COMPLETED','REJECTED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  shipped_at DATETIME NULL,
  received_at DATETIME NULL,
  notes TEXT,
  CONSTRAINT fk_transfer_source FOREIGN KEY(source_warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_transfer_destination FOREIGN KEY(destination_warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_transfer_requester FOREIGN KEY(requested_by) REFERENCES users(id),
  CONSTRAINT fk_transfer_approver FOREIGN KEY(approved_by) REFERENCES users(id),
  CONSTRAINT chk_transfer_different_warehouses CHECK(source_warehouse_id <> destination_warehouse_id),
  INDEX idx_transfer_status(status)
) ENGINE=InnoDB;

CREATE TABLE stock_transfer_items (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  transfer_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  quantity DECIMAL(18,3) NOT NULL,
  received_quantity DECIMAL(18,3) NOT NULL DEFAULT 0,
  unit_cost DECIMAL(18,2) NOT NULL DEFAULT 0,
  CONSTRAINT fk_sti_transfer FOREIGN KEY(transfer_id) REFERENCES stock_transfers(id),
  CONSTRAINT fk_sti_product_transfer FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT chk_transfer_item_qty CHECK(quantity > 0 AND received_quantity >= 0 AND received_quantity <= quantity)
) ENGINE=InnoDB;

-- 8. IMMUTABLE STOCK LEDGER
CREATE TABLE stock_movements (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  movement_code VARCHAR(50) NOT NULL UNIQUE,
  product_id BIGINT UNSIGNED NOT NULL,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  location_id BIGINT UNSIGNED NULL,
  movement_type ENUM('RECEIPT','ISSUE','ADJUSTMENT_IN','ADJUSTMENT_OUT','TRANSFER_IN','TRANSFER_OUT','RETURN_IN','RETURN_OUT') NOT NULL,
  quantity_delta DECIMAL(18,3) NOT NULL,
  unit_cost DECIMAL(18,2) NOT NULL DEFAULT 0,
  reference_type VARCHAR(40) NOT NULL,
  reference_id BIGINT UNSIGNED NOT NULL,
  performed_by BIGINT UNSIGNED NOT NULL,
  occurred_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  notes VARCHAR(500),
  CONSTRAINT fk_movement_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_movement_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_movement_location FOREIGN KEY(location_id) REFERENCES warehouse_locations(id),
  CONSTRAINT fk_movement_user FOREIGN KEY(performed_by) REFERENCES users(id),
  INDEX idx_movement_product_date(product_id, occurred_at),
  INDEX idx_movement_warehouse_date(warehouse_id, occurred_at),
  INDEX idx_movement_reference(reference_type, reference_id)
) ENGINE=InnoDB;

-- 9. AUDIT / NOTIFICATIONS
CREATE TABLE audit_logs (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NULL,
  action VARCHAR(80) NOT NULL,
  entity_type VARCHAR(80) NOT NULL,
  entity_id BIGINT UNSIGNED NULL,
  old_values JSON NULL,
  new_values JSON NULL,
  ip_address VARCHAR(45),
  user_agent VARCHAR(500),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_audit_user FOREIGN KEY(user_id) REFERENCES users(id),
  INDEX idx_audit_user_date(user_id, created_at),
  INDEX idx_audit_entity(entity_type, entity_id),
  INDEX idx_audit_action(action)
) ENGINE=InnoDB;

CREATE TABLE notifications (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(180) NOT NULL,
  message VARCHAR(1000) NOT NULL,
  notification_type ENUM('INFO','SUCCESS','WARNING','ERROR','APPROVAL','LOW_STOCK') NOT NULL DEFAULT 'INFO',
  reference_type VARCHAR(50),
  reference_id BIGINT UNSIGNED,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  read_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_notifications_user FOREIGN KEY(user_id) REFERENCES users(id),
  INDEX idx_notifications_user_read(user_id, is_read, created_at)
) ENGINE=InnoDB;

-- 10. AI DATA / TRACEABILITY
CREATE TABLE ai_forecasts (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT UNSIGNED NOT NULL,
  warehouse_id BIGINT UNSIGNED NULL,
  forecast_date DATE NOT NULL,
  horizon_days INT NOT NULL,
  predicted_quantity DECIMAL(18,3) NOT NULL,
  lower_bound DECIMAL(18,3) NULL,
  upper_bound DECIMAL(18,3) NULL,
  model_name VARCHAR(120) NOT NULL,
  model_version VARCHAR(60),
  evaluation_metric JSON NULL,
  generated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_forecast_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_forecast_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  INDEX idx_forecast_product_date(product_id, forecast_date)
) ENGINE=InnoDB;

CREATE TABLE ai_reorder_recommendations (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT UNSIGNED NOT NULL,
  warehouse_id BIGINT UNSIGNED NOT NULL,
  current_available DECIMAL(18,3) NOT NULL,
  forecast_demand DECIMAL(18,3) NOT NULL,
  lead_time_days INT NOT NULL,
  safety_stock DECIMAL(18,3) NOT NULL,
  suggested_quantity DECIMAL(18,3) NOT NULL,
  rationale VARCHAR(1000),
  status ENUM('NEW','VIEWED','ACCEPTED','DISMISSED','ORDER_CREATED') NOT NULL DEFAULT 'NEW',
  generated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewed_by BIGINT UNSIGNED NULL,
  reviewed_at DATETIME NULL,
  CONSTRAINT fk_reorder_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_reorder_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_reorder_reviewer FOREIGN KEY(reviewed_by) REFERENCES users(id),
  INDEX idx_reorder_status(status, generated_at)
) ENGINE=InnoDB;

CREATE TABLE ai_anomalies (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT UNSIGNED NULL,
  warehouse_id BIGINT UNSIGNED NULL,
  anomaly_type VARCHAR(80) NOT NULL,
  severity ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL,
  detected_value JSON NULL,
  explanation VARCHAR(1200) NOT NULL,
  status ENUM('OPEN','ACKNOWLEDGED','RESOLVED','FALSE_POSITIVE') NOT NULL DEFAULT 'OPEN',
  detected_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewed_by BIGINT UNSIGNED NULL,
  reviewed_at DATETIME NULL,
  CONSTRAINT fk_anomaly_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT fk_anomaly_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_anomaly_reviewer FOREIGN KEY(reviewed_by) REFERENCES users(id),
  INDEX idx_anomaly_status_severity(status, severity)
) ENGINE=InnoDB;

CREATE TABLE ai_assistant_conversations (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(180),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_ai_conversation_user FOREIGN KEY(user_id) REFERENCES users(id),
  INDEX idx_ai_conversation_user(user_id, updated_at)
) ENGINE=InnoDB;

CREATE TABLE ai_assistant_messages (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT UNSIGNED NOT NULL,
  sender ENUM('USER','ASSISTANT','SYSTEM') NOT NULL,
  message_text TEXT NOT NULL,
  metadata JSON NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ai_message_conversation FOREIGN KEY(conversation_id) REFERENCES ai_assistant_conversations(id),
  INDEX idx_ai_messages_conversation(conversation_id, created_at)
) ENGINE=InnoDB;

-- Helpful read-only view. Quantity is derived from inventory rows.
CREATE OR REPLACE VIEW v_inventory_summary AS
SELECT
  w.id AS warehouse_id,
  w.warehouse_code,
  w.warehouse_name,
  p.id AS product_id,
  p.sku,
  p.product_name,
  u.unit_code,
  SUM(i.quantity_on_hand) AS quantity_on_hand,
  SUM(i.quantity_reserved) AS quantity_reserved,
  SUM(i.quantity_available) AS quantity_available,
  SUM(i.quantity_on_hand * i.average_cost) AS inventory_value,
  p.min_stock,
  p.reorder_point
FROM inventory i
JOIN warehouses w ON w.id = i.warehouse_id
JOIN products p ON p.id = i.product_id
JOIN units u ON u.id = p.unit_id
GROUP BY w.id, w.warehouse_code, w.warehouse_name, p.id, p.sku,
         p.product_name, u.unit_code, p.min_stock, p.reorder_point;

-- Notes:
-- 1) inventory is the current balance; stock_movements is the immutable ledger.
-- 2) Update inventory and insert stock_movements in the SAME DB transaction.
-- 3) Use SELECT ... FOR UPDATE or optimistic versioning when changing balances.
-- 4) Approval_records.entity_id is polymorphic and is intentionally not an FK.
--    Validate the referenced entity in the application service.
-- 5) For production, add database migrations (Flyway/Liquibase) rather than
--    relying on destructive DROP statements in this bootstrap script.
