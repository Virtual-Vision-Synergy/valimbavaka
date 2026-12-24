-- liquibase formatted sql

-- changeset randy:2026_12_24-96-1
-- comment: DEP-03 - seul l'administrateur saisit et consulte les decaissements
DELETE FROM role_permissions
WHERE role_id IN (SELECT id FROM roles WHERE name = 'SELLER')
  AND permission_id IN (SELECT id FROM permissions WHERE code IN ('withdrawals.read', 'withdrawals.create'));
-- rollback INSERT INTO role_permissions (role_id, permission_id) SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN ('withdrawals.read', 'withdrawals.create') WHERE r.name = 'SELLER';
