-- liquibase formatted sql

-- changeset randy:2026_12_24-10-1
-- comment: JR-09 - verifier les ecarts de comptage : reserve a l'administrateur
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'days.review-gaps', 'Voir l''attendu avant de compter et vérifier les écarts de clôture', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code = 'days.review-gaps'
WHERE r.name = 'ADMIN';
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code = 'days.review-gaps');
-- rollback DELETE FROM permissions WHERE code = 'days.review-gaps';

-- changeset randy:2026_12_24-10-2
-- comment: JR-09 - un ecart peut attendre son motif (recomptage) : le motif devient obligatoire au verrouillage, plus a l'enregistrement
ALTER TABLE day_closing_counts
    DROP CONSTRAINT ck_day_closing_counts_reason_gap,
    ADD COLUMN confirmed  BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN seen_gap   NUMERIC(14, 3),
    ADD COLUMN note       VARCHAR(300),
    ADD COLUMN counted_by UUID,
    ADD CONSTRAINT ck_day_closing_counts_reason_gap CHECK (counted_quantity <> theoretical_quantity OR reason IS NULL);
-- rollback DELETE FROM day_closing_counts WHERE counted_quantity <> theoretical_quantity AND reason IS NULL;
-- rollback ALTER TABLE day_closing_counts DROP CONSTRAINT ck_day_closing_counts_reason_gap, DROP COLUMN confirmed, DROP COLUMN seen_gap, DROP COLUMN note, DROP COLUMN counted_by, ADD CONSTRAINT ck_day_closing_counts_reason_gap CHECK ((counted_quantity = theoretical_quantity AND reason IS NULL) OR (counted_quantity <> theoretical_quantity AND reason IS NOT NULL));

-- changeset randy:2026_12_24-10-3
-- comment: JR-09 - caisse comptee a l'aveugle : recomptage, ecart montre et explication
ALTER TABLE day_closing_cash
    ADD COLUMN confirmed BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN seen_gap  NUMERIC(19, 2),
    ADD COLUMN note      VARCHAR(300);
-- rollback ALTER TABLE day_closing_cash DROP COLUMN confirmed, DROP COLUMN seen_gap, DROP COLUMN note;

-- changeset randy:2026_12_24-10-4
-- comment: JR-09 - ecarts constates au verrouillage, a verifier par l'administrateur ; article_id nul pour un ecart de caisse
CREATE TABLE closing_gaps
(
    id              UUID           NOT NULL,
    business_day_id UUID           NOT NULL,
    business_date   DATE           NOT NULL,
    location_id     UUID           NOT NULL,
    article_id      UUID,
    expected        NUMERIC(19, 3) NOT NULL,
    counted         NUMERIC(19, 3) NOT NULL,
    seen_gap        NUMERIC(19, 3),
    value_amount    NUMERIC(19, 2) NOT NULL,
    reason          VARCHAR(30),
    note            VARCHAR(300),
    counted_by      UUID,
    status          VARCHAR(20)    NOT NULL,
    final_reason    VARCHAR(30),
    review_note     VARCHAR(300),
    reviewed_at     TIMESTAMPTZ,
    reviewed_by     UUID,
    created_at      TIMESTAMPTZ    NOT NULL,
    updated_at      TIMESTAMPTZ    NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_closing_gaps PRIMARY KEY (id),
    CONSTRAINT uq_closing_gaps_line UNIQUE NULLS NOT DISTINCT (business_day_id, location_id, article_id),
    CONSTRAINT fk_closing_gaps_day FOREIGN KEY (business_day_id) REFERENCES business_days (id),
    CONSTRAINT fk_closing_gaps_location FOREIGN KEY (location_id) REFERENCES stock_locations (id),
    CONSTRAINT fk_closing_gaps_article FOREIGN KEY (article_id) REFERENCES articles (id),
    CONSTRAINT ck_closing_gaps_status CHECK (status IN ('TO_REVIEW', 'REVIEWED')),
    CONSTRAINT ck_closing_gaps_reason CHECK (reason IN ('BREAKAGE', 'LOSS', 'ENTRY_ERROR', 'SAMPLE', 'OTHER')),
    CONSTRAINT ck_closing_gaps_final_reason CHECK (final_reason IN ('BREAKAGE', 'LOSS', 'ENTRY_ERROR', 'SAMPLE', 'OTHER')),
    CONSTRAINT ck_closing_gaps_reviewed CHECK ((status = 'REVIEWED') = (reviewed_at IS NOT NULL))
);
CREATE INDEX ix_closing_gaps_status_date ON closing_gaps (status, business_date DESC);
-- rollback DROP TABLE closing_gaps;
