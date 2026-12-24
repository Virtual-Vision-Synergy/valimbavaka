-- liquibase formatted sql

-- changeset randy:2026_12_24-30-1
-- comment: LIV-09 - moyen de paiement dit par le livreur (vide = non precise, compte comme especes a la livraison) et motif d'une annulation avant le depart
ALTER TABLE delivery_orders
    ADD COLUMN payment_method VARCHAR(20),
    ADD COLUMN cancellation_reason VARCHAR(280),
    ADD CONSTRAINT ck_delivery_orders_payment_method CHECK (payment_method IN ('CASH', 'MVOLA', 'ORANGE_MONEY'));
-- rollback ALTER TABLE delivery_orders DROP CONSTRAINT ck_delivery_orders_payment_method;
-- rollback ALTER TABLE delivery_orders DROP COLUMN cancellation_reason;
-- rollback ALTER TABLE delivery_orders DROP COLUMN payment_method;

-- changeset randy:2026_12_24-30-2
-- comment: LIV-09 - un echec signale avant le depart des articles n'a pas de retour de stock : seul le motif reste obligatoire
ALTER TABLE delivery_orders DROP CONSTRAINT ck_delivery_orders_failed_has_reason;
ALTER TABLE delivery_orders ADD CONSTRAINT ck_delivery_orders_failed_has_reason
    CHECK (status <> 'FAILED' OR failure_reason IS NOT NULL);
-- rollback ALTER TABLE delivery_orders DROP CONSTRAINT ck_delivery_orders_failed_has_reason;
-- rollback ALTER TABLE delivery_orders ADD CONSTRAINT ck_delivery_orders_failed_has_reason CHECK (status <> 'FAILED' OR (failure_reason IS NOT NULL AND return_transfer_id IS NOT NULL)) NOT VALID;

-- changeset randy:2026_12_24-30-3
-- comment: LIV-09 - modifier ou annuler une commande a livrer avant son depart est reserve a l'administrateur
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'deliveries.update', 'Modifier une commande a livrer avant son depart', now(), now()),
       (gen_random_uuid(), 'deliveries.cancel', 'Annuler une commande a livrer avant son depart', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code IN ('deliveries.update', 'deliveries.cancel')
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code IN ('deliveries.update', 'deliveries.cancel'));
-- rollback DELETE FROM permissions WHERE code IN ('deliveries.update', 'deliveries.cancel');
