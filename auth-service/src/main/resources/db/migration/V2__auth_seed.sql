INSERT INTO roles (name, description) VALUES
    ('SUPER_ADMIN', 'Platform administrator'),
    ('TENANT_ADMIN', 'College / organization administrator'),
    ('USER', 'Read-only student viewer')
ON CONFLICT (name) DO NOTHING;

INSERT INTO tenants (tenant_code, tenant_name, email, status) VALUES
    ('PLATFORM', 'ERP Platform', 'superadmin@erp.local', 'ACTIVE'),
    ('COLLEGE001', 'ABC College', 'admin@collegeA.com', 'ACTIVE'),
    ('COLLEGE002', 'XYZ College', 'admin@collegeB.com', 'ACTIVE'),
    ('COLLEGE003', 'PQR College', 'admin@collegeC.com', 'ACTIVE')
ON CONFLICT (tenant_code) DO NOTHING;

INSERT INTO users (tenant_id, username, password_hash, name, role, active) VALUES
    ('PLATFORM', 'superadmin@erp.local', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Platform Super Admin', 'SUPER_ADMIN', TRUE),
    ('COLLEGE001', 'admin@collegeA.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'College A Admin', 'TENANT_ADMIN', TRUE),
    ('COLLEGE001', 'user@collegeA.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'College A User', 'USER', TRUE),
    ('COLLEGE002', 'admin@collegeB.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'College B Admin', 'TENANT_ADMIN', TRUE),
    ('COLLEGE002', 'user@collegeB.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'College B User', 'USER', TRUE),
    ('COLLEGE003', 'admin@collegeC.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'College C Admin', 'TENANT_ADMIN', TRUE)
ON CONFLICT (username) DO NOTHING;
