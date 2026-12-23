-- liquibase formatted sql

-- changeset randy:2026_12_23-40-1
-- comment: VTE-10 - part offerte d'une ligne de vente : elle sort du stock sans etre payee, sa valeur est dans la remise
ALTER TABLE sale_lines
    ADD COLUMN offered_quantity NUMERIC(12, 3) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_sale_lines_offered_quantity CHECK (offered_quantity BETWEEN 0 AND quantity);
-- rollback ALTER TABLE sale_lines DROP CONSTRAINT ck_sale_lines_offered_quantity;
-- rollback ALTER TABLE sale_lines DROP COLUMN offered_quantity;

-- changeset randy:2026_12_23-40-2
-- comment: VTE-10 - offrir un article a la caisse est reserve a l'administrateur
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'sales.offer', 'Offrir un article a la caisse', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'sales.offer'
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'sales.offer');
-- rollback DELETE FROM permissions WHERE code = 'sales.offer';

-- changeset randy:2026_12_23-40-3
-- comment: TRF-03 - le retour de stock est reserve a l'administrateur (demande du client du 23/12/2026)
DELETE FROM role_permissions
WHERE role_id IN (SELECT id FROM roles WHERE name = 'SELLER')
  AND permission_id IN (SELECT id FROM permissions WHERE code = 'transfers.return');
-- rollback INSERT INTO role_permissions (role_id, permission_id) SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code = 'transfers.return' WHERE r.name = 'SELLER';
