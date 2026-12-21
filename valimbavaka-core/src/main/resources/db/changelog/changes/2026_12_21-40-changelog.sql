-- liquibase formatted sql

-- changeset mana:2026_12_21-40-1
-- comment: JR-06 - caisse du soir par jour et emplacement : especes attendues et autres moyens calcules depuis les ventes puis figes au verrouillage, montant compte saisi avec son auteur et sa date. Les journees cloturees avant cette table n'ont pas de ligne : aucun montant n'est invente
CREATE TABLE day_closing_cash
(
    id                   UUID           NOT NULL,
    business_day_id      UUID           NOT NULL,
    location_id          UUID           NOT NULL,
    expected_amount      NUMERIC(19, 2) NOT NULL,
    other_methods_amount NUMERIC(19, 2) NOT NULL,
    counted_amount       NUMERIC(19, 2),
    counted_at           TIMESTAMPTZ,
    counted_by           UUID,
    created_at           TIMESTAMPTZ    NOT NULL,
    updated_at           TIMESTAMPTZ    NOT NULL,
    created_by           UUID,
    updated_by           UUID,
    version              BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_day_closing_cash PRIMARY KEY (id),
    CONSTRAINT uq_day_closing_cash_location UNIQUE (business_day_id, location_id),
    CONSTRAINT fk_day_closing_cash_day FOREIGN KEY (business_day_id) REFERENCES business_days (id),
    CONSTRAINT fk_day_closing_cash_location FOREIGN KEY (location_id) REFERENCES stock_locations (id),
    CONSTRAINT fk_day_closing_cash_counted_by FOREIGN KEY (counted_by) REFERENCES users (id),
    CONSTRAINT ck_day_closing_cash_counted CHECK (counted_amount >= 0),
    CONSTRAINT ck_day_closing_cash_counted_at CHECK ((counted_amount IS NULL) = (counted_at IS NULL))
);
-- rollback DROP TABLE day_closing_cash;
