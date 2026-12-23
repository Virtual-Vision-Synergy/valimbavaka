-- liquibase formatted sql

-- changeset randy:2026_12_23-30-1
-- comment: PRO-01 - arret d'une promotion saisie par erreur : terminee des cet instant, meme si sa periode court encore ; NULL = jamais arretee
ALTER TABLE promotions
    ADD COLUMN stopped_at TIMESTAMPTZ;
-- rollback ALTER TABLE promotions DROP COLUMN stopped_at;
