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
