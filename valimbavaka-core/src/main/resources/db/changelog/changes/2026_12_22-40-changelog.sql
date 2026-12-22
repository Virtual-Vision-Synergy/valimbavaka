-- liquibase formatted sql

-- changeset mana:2026_12_22-40-1
-- comment: JR-06 - une vendeuse peut compter et cloturer la journee (decision client du 22/12/2026)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'days.close'
WHERE r.name = 'SELLER';
-- rollback DELETE FROM role_permissions WHERE role_id IN (SELECT id FROM roles WHERE name = 'SELLER') AND permission_id IN (SELECT id FROM permissions WHERE code = 'days.close');
