-- liquibase formatted sql

-- changeset mana:2026_12_22-30-1
-- comment: JR-01 - repartir le stock du matin vers toutes les destinations : reserve a l'administrateur
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'days.dispatch-all', 'Répartir le stock du matin vers toutes les destinations', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'days.dispatch-all'
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'days.dispatch-all');
-- rollback DELETE FROM permissions WHERE code = 'days.dispatch-all';

-- changeset mana:2026_12_22-30-2
-- comment: JR-01 - une vendeuse peut ouvrir la journee, stock vers la boutique seulement ; days.close reste a l'administrateur
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'days.open'
WHERE r.name = 'SELLER';
-- rollback DELETE FROM role_permissions WHERE role_id IN (SELECT id FROM roles WHERE name = 'SELLER') AND permission_id IN (SELECT id FROM permissions WHERE code = 'days.open');
