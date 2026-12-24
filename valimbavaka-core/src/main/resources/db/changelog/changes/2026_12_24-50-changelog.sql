-- liquibase formatted sql

-- changeset randy:2026_12_24-50-1
-- comment: SRV-05 - reglement (vide = non saisi, prestations anterieures) et annulation motivee d'une prestation
ALTER TABLE service_records
    ADD COLUMN payment_method VARCHAR(20),
    ADD COLUMN status         VARCHAR(20) NOT NULL DEFAULT 'VALIDATED',
    ADD COLUMN cancel_reason  VARCHAR(200),
    ADD COLUMN cancelled_at   TIMESTAMPTZ,
    ADD CONSTRAINT ck_service_records_payment_method
        CHECK (payment_method IN ('CASH', 'MVOLA', 'ORANGE_MONEY', 'CARD')),
    ADD CONSTRAINT ck_service_records_status CHECK (status IN ('VALIDATED', 'CANCELLED')),
    ADD CONSTRAINT ck_service_records_cancelled CHECK (
        (status = 'CANCELLED') = (cancelled_at IS NOT NULL AND cancel_reason IS NOT NULL)
    );
CREATE INDEX ix_service_records_cancelled_at ON service_records (cancelled_at) WHERE cancelled_at IS NOT NULL;
-- rollback DROP INDEX ix_service_records_cancelled_at;
-- rollback ALTER TABLE service_records DROP CONSTRAINT ck_service_records_cancelled, DROP CONSTRAINT ck_service_records_status, DROP CONSTRAINT ck_service_records_payment_method;
-- rollback ALTER TABLE service_records DROP COLUMN cancelled_at, DROP COLUMN cancel_reason, DROP COLUMN status, DROP COLUMN payment_method;

-- changeset randy:2026_12_24-50-2
-- comment: SRV-05 - quantite de la recette au moment de la prestation (0 = hors recette, vide = inconnue)
ALTER TABLE service_record_products
    ADD COLUMN recipe_quantity NUMERIC(12, 3),
    ADD CONSTRAINT ck_service_record_products_recipe_quantity CHECK (recipe_quantity >= 0);
-- rollback ALTER TABLE service_record_products DROP CONSTRAINT ck_service_record_products_recipe_quantity;
-- rollback ALTER TABLE service_record_products DROP COLUMN recipe_quantity;

-- changeset randy:2026_12_24-50-3
-- comment: SRV-05 - seul l'administrateur annule une prestation
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'service-records.cancel', 'Annuler une prestation salon', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'service-records.cancel'
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'service-records.cancel');
-- rollback DELETE FROM permissions WHERE code = 'service-records.cancel';

-- changeset randy:2026_12_24-50-4
-- comment: SRV-05 - retour de shooting par article : rendu, casse, perdu ; une sortie deja reintegree est rendue en entier
ALTER TABLE shooting_items
    ADD COLUMN returned_quantity NUMERIC(12, 3) NOT NULL DEFAULT 0,
    ADD COLUMN broken_quantity   NUMERIC(12, 3) NOT NULL DEFAULT 0,
    ADD COLUMN lost_quantity     NUMERIC(12, 3) NOT NULL DEFAULT 0;
UPDATE shooting_items
SET returned_quantity = quantity
WHERE shooting_id IN (SELECT id FROM shootings WHERE status = 'RETURNED');
ALTER TABLE shooting_items
    ADD CONSTRAINT ck_shooting_items_settled CHECK (
        returned_quantity >= 0 AND broken_quantity >= 0 AND lost_quantity >= 0
            AND returned_quantity + broken_quantity + lost_quantity <= quantity
    );
-- rollback ALTER TABLE shooting_items DROP CONSTRAINT ck_shooting_items_settled;
-- rollback ALTER TABLE shooting_items DROP COLUMN lost_quantity, DROP COLUMN broken_quantity, DROP COLUMN returned_quantity;
