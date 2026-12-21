-- liquibase formatted sql

-- changeset mana:2026_12_21-31-1
-- comment: COM-05 - historique date des taux de commission (regle de canal, vendeuse, service salon) : le recalcul applique le taux en vigueur le jour de la vente ; un taux nul = aucun taux a ce niveau
CREATE TABLE commission_rate_periods
(
    id                 UUID        NOT NULL,
    origin             VARCHAR(20) NOT NULL,
    target_id          UUID        NOT NULL,
    effective_from     DATE        NOT NULL,
    rate               NUMERIC(5, 2),
    calculation_base   VARCHAR(20),
    commission_rule_id UUID,
    created_at         TIMESTAMPTZ NOT NULL,
    updated_at         TIMESTAMPTZ NOT NULL,
    created_by         UUID,
    updated_by         UUID,
    version            BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_commission_rate_periods PRIMARY KEY (id),
    CONSTRAINT uq_commission_rate_periods_target UNIQUE (origin, target_id, effective_from),
    CONSTRAINT fk_commission_rate_periods_commission_rule_id
        FOREIGN KEY (commission_rule_id) REFERENCES commission_rules (id),
    CONSTRAINT ck_commission_rate_periods_origin CHECK (origin IN ('SALON_SERVICE', 'SALES_CHANNEL', 'SELLER')),
    CONSTRAINT ck_commission_rate_periods_rate CHECK (rate BETWEEN 0 AND 100),
    CONSTRAINT ck_commission_rate_periods_calculation_base CHECK (calculation_base IN ('REVENUE', 'MARGIN')),
    CONSTRAINT ck_commission_rate_periods_terms CHECK ((rate IS NULL) = (calculation_base IS NULL)),
    CONSTRAINT ck_commission_rate_periods_rule
        CHECK ((commission_rule_id IS NOT NULL) = (origin = 'SALES_CHANNEL' AND rate IS NOT NULL))
);
-- rollback DROP TABLE commission_rate_periods;

-- changeset mana:2026_12_21-31-2
-- comment: COM-05 - reprise : les taux actuels valent depuis le 01/01/2000, avant toute vente, pour ne changer aucun montant existant
INSERT INTO commission_rate_periods (id, origin, target_id, effective_from, rate, calculation_base,
                                     commission_rule_id, created_at, updated_at)
SELECT gen_random_uuid(), 'SALES_CHANNEL', r.sales_channel_id, DATE '2000-01-01', r.rate, r.calculation_base,
       r.id, now(), now()
FROM commission_rules r
WHERE r.is_active;

INSERT INTO commission_rate_periods (id, origin, target_id, effective_from, rate, calculation_base, created_at,
                                     updated_at)
SELECT gen_random_uuid(), 'SELLER', u.id, DATE '2000-01-01', u.commission_rate, 'REVENUE', now(), now()
FROM users u
WHERE u.commission_rate IS NOT NULL;

INSERT INTO commission_rate_periods (id, origin, target_id, effective_from, rate, calculation_base, created_at,
                                     updated_at)
SELECT gen_random_uuid(), 'SALON_SERVICE', s.id, DATE '2000-01-01', s.commission_rate,
       CASE WHEN s.commission_rate IS NULL THEN NULL ELSE 'REVENUE' END, now(), now()
FROM salon_services s;
-- rollback DELETE FROM commission_rate_periods;
