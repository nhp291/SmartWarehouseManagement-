-- ============================================================
-- V13: High-Performance Search Indexes (MySQL 8.0 FULLTEXT ngram + B-Tree Prefix)
-- Eliminates full-table scans from LIKE '%keyword%' on large datasets
-- and accelerates Vietnamese substring & prefix code searches.
-- ============================================================

-- 1. MySQL 8.0 FULLTEXT indexes with ngram parser (built-in n-gram / trigram-like substring search)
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

-- 2. B-Tree Prefix Indexes for fast LIKE 'prefix%' lookups on names & usernames
-- (Document codes & SKUs already have unique B-Tree indexes: uk_products_sku, uk_po_number, etc.)
CREATE INDEX idx_categories_name ON categories (name);
CREATE INDEX idx_units_name ON units (name);
CREATE INDEX idx_suppliers_name ON suppliers (name);
CREATE INDEX idx_customers_name ON customers (name);
CREATE INDEX idx_warehouses_name ON warehouses (name);
CREATE INDEX idx_users_full_name ON users (full_name);
CREATE INDEX idx_audit_logs_actor_username ON audit_logs (actor_username);
