-- liquibase formatted sql

-- changeset mana:2026_12_21-41-1
-- comment: TRF-03 - transfert manuel entre deux emplacements, reserve a l'administrateur (la vendeuse garde transfers.return)
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'transfers.create', 'Enregistrer un transfert manuel entre emplacements', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'transfers.create'
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'transfers.create');
-- rollback DELETE FROM permissions WHERE code = 'transfers.create';
