-- liquibase formatted sql

-- changeset randy:2026_12_24-40-1
-- comment: STK-07 - une reception contre-passee rend son bon : une nouvelle reception peut le reprendre
DROP INDEX uq_supplier_receipts_restock_order;
CREATE UNIQUE INDEX uq_supplier_receipts_restock_order ON supplier_receipts (restock_order_id)
    WHERE restock_order_id IS NOT NULL AND status = 'VALIDATED';
-- rollback DROP INDEX uq_supplier_receipts_restock_order;
-- rollback CREATE UNIQUE INDEX uq_supplier_receipts_restock_order ON supplier_receipts (restock_order_id) WHERE restock_order_id IS NOT NULL;

-- changeset randy:2026_12_24-40-2
-- comment: STK-07 - une ligne de reception se corrige jusqu'a zero (article saisi par erreur)
ALTER TABLE supplier_receipt_lines DROP CONSTRAINT ck_supplier_receipt_lines_quantity;
ALTER TABLE supplier_receipt_lines ADD CONSTRAINT ck_supplier_receipt_lines_quantity CHECK (quantity >= 0);
-- rollback ALTER TABLE supplier_receipt_lines DROP CONSTRAINT ck_supplier_receipt_lines_quantity;
-- rollback ALTER TABLE supplier_receipt_lines ADD CONSTRAINT ck_supplier_receipt_lines_quantity CHECK (quantity > 0);

-- changeset randy:2026_12_24-40-3
-- comment: STK-07 - un lot termine par erreur s'annule (mouvements inverses)
ALTER TABLE production_batches DROP CONSTRAINT ck_production_batches_status;
ALTER TABLE production_batches ADD CONSTRAINT ck_production_batches_status CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'));
-- rollback ALTER TABLE production_batches DROP CONSTRAINT ck_production_batches_status;
-- rollback ALTER TABLE production_batches ADD CONSTRAINT ck_production_batches_status CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED'));

-- changeset randy:2026_12_24-40-4
-- comment: STK-07 - annuler un lot est reserve a l'administrateur
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'production.cancel', 'Annuler un lot de production termine', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'production.cancel'
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'production.cancel');
-- rollback DELETE FROM permissions WHERE code = 'production.cancel';
