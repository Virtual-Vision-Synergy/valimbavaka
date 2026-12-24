-- liquibase formatted sql

-- changeset randy:2026_12_24-70-1
-- comment: SYS-17 - heure de remplacement d'un refresh token : reste accepte quelques secondes (deux onglets, reponse perdue)
ALTER TABLE refresh_tokens
    ADD COLUMN rotated_at TIMESTAMPTZ;
-- rollback ALTER TABLE refresh_tokens DROP COLUMN rotated_at;

-- changeset randy:2026_12_24-70-2
-- comment: SYS-17 - chaque compte laisse une trace au journal quand il abandonne une saisie jamais envoyee
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'sync.discard', 'Abandonner une saisie en attente, avec trace au journal', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'sync.discard'
WHERE r.name IN ('ADMIN', 'SELLER', 'DELIVERY_DRIVER');
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'sync.discard');
-- rollback DELETE FROM permissions WHERE code = 'sync.discard';
