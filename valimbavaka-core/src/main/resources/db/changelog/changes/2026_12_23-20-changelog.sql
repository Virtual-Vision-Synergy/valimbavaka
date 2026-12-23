-- liquibase formatted sql

-- changeset randy:2026_12_23-20-1
-- comment: STK-06 - contre-passer une reception et saisir son cout ont leur propre permission, reservee a l'administrateur
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'stocks.reverse', 'Contre-passer une reception fournisseur', now(), now()),
       (gen_random_uuid(), 'stocks.cost', 'Saisir le cout d''achat d''une reception fournisseur', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code IN ('stocks.reverse', 'stocks.cost')
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code IN ('stocks.reverse', 'stocks.cost'));
-- rollback DELETE FROM permissions WHERE code IN ('stocks.reverse', 'stocks.cost');

-- changeset randy:2026_12_23-20-2
-- comment: STK-06, TRF-03 - la vendeuse enregistre une reception fournisseur et un transfert, sans pouvoir les corriger
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code IN ('stocks.receive', 'transfers.create')
WHERE r.name = 'SELLER';
-- rollback DELETE FROM role_permissions WHERE role_id IN (SELECT id FROM roles WHERE name = 'SELLER') AND permission_id IN (SELECT id FROM permissions WHERE code IN ('stocks.receive', 'transfers.create'));
