-- liquibase formatted sql

-- changeset randy:2026_12_29-102-1
-- comment: SYS-20 - permission de consultation de l'etat des sauvegardes, reservee a l'administrateur
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'backups.read', 'Consulter l''etat des sauvegardes', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'backups.read'
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'backups.read');
-- rollback DELETE FROM permissions WHERE code = 'backups.read';
