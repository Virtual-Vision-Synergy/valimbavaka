# Scénario de test — VTE-14 · Remise spéciale à la caisse, réservée à l'administrateur

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_24-90-changelog.sql` ; journée du jour ouverte ; un administrateur, une vendeuse.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Pourcentage | 10 % de 20 000 | aperçu 18 000 avant d'appliquer, puis net 18 000 | `pos-special.spec.ts` « montre le net d'un pourcentage… » | ☐ | ✅ main |
| 1b | Montant | 5 500 sur 25 500 | 201, remise 5 500, net et paiement 20 000 | `SaleIT.createSale_specialDiscountByTheAdministrator_lowersTheNetAndKeepsItApart` | ☐ | ✅ main |
| 2 | Avec une promotion | 17 000, promotion 2 550, remise 1 450 | remise totale 4 000, dont 1 450 à part | `SaleDiscountsTest.of_specialDiscount_isAddedAfterThePromotionAndKeptApart` | ☐ | — |
| 2b | Avec promotion et offert | 2 savons dont 1 offert, 15 %, puis 10 % | 10 % des 7 225 restants, soit 723 | `pos-cart.spec.ts` « retire la remise de l'administrateur du net… » | ☐ | — |
| 2c | Ligne offerte | savon offert, 2 000 sur l'huile à 20 000 | savon 0, huile 18 000 | `SaleTest.record_specialDiscount_isSpreadOverWhatEachLineStillCosts` | ☐ | — |
| 3 | Bornes | 0 ; −1 ; 25 500 et 30 000 sur 25 500 ; 1,234 | 422, stock inchangé | `SaleIT.createSale_specialDiscountZeroNegativeOrWholeTicket_returns422`, `SaleDiscountsTest.of_specialDiscountLeavingNothingToPay_throwsBusinessException` | ☐ | ✅ main |
| 3b | Bornes à la caisse | 100 % ; texte ; vide | message, « Appliquer » désactivé | `pos-special.spec.ts` « refuse une remise… », « ne garde que les chiffres… » | ☐ | ✅ main |
| 3c | Article retiré après la remise | 8 500 sur 8 500 | sans effet, net 8 500 | `pos-cart.spec.ts` « ignore une remise qui ne laisse rien à payer… » | ☐ | — |
| 4 | Vendeuse | `specialDiscount` 5 500 | 403, stock inchangé ; option absente | `SaleIT.createSale_specialDiscountBySeller_returns403AndTakesNoStock`, `SalePolicyTest.check_specialDiscountWithoutThePermission_isDenied`, `pos-ticket.spec.ts` « ne propose la remise spéciale qu'à l'administrateur » | ☐ | ✅ main |
| 5 | Journal | 1 500 sur 25 500 | « · remise spéciale 1 500 Ar » | `SaleLedgerTest.post_specialDiscount_isTracedInTheJournal` | ☐ | ✅ main |
| 6 | Ticket en attente | 2 000 sur 17 000 | administrateur 15 000 ; vendeuse 17 000 | `held-ticket.spec.ts` « remise spéciale d'un ticket en attente » | ☐ | — |
| 7 | Corps envoyé | sans remise ; 1 500 | champ absent ; `specialDiscount` 1 500 | `pos-mapping.spec.ts` « n'envoie la remise spéciale que… » | ☐ | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Administrateur : caisse, 2 articles, remise spéciale 10 %, encaisser | net réduit, reçu avec la ligne « Remise » | 🧪 |
| R2 | Vendeuse : caisse | pas de « Remise spéciale » | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration migrée ; écran PC (1366 px)
  et téléphone (390 px).
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
