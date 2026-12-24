-- ============================================================
-- V12: Transfer PO creation/submission/cancel permissions from
--      PURCHASING_STAFF to WAREHOUSE_MANAGER (preserving Maker-Checker:
--      WAREHOUSE_MANAGER creates/submits, MANAGER approves)
-- ============================================================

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
