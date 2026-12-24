# Scénario de test — COM-07 · Total des ventes à côté des commissions

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte ; un administrateur, une vendeuse payée à 5 %.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Total par vendeuse | 2 ventes de 8 500 | 17 000 à côté de 850 à valider | `CommissionValidationIT.getSellers_sellerWithComputedCommissions_isToValidateWithCountAndTotal` | ☐ | ✅ main |
| 1b | Colonne à l'écran | 17 000 et 25 500 | « 17 000 Ar », « 25 500 Ar » | `commission-list-page.spec.ts` « should show the status to validate or validated of each seller, with the totals » | ☐ | ✅ main |
| 2 | Suivi du mois | 17 000 | « Total des ventes 17 000 » en premier chiffre | `commissions-page.spec.ts` « should show the total of the sales next to the commission » | ☐ | ✅ main |
| 3 | Une vente validée, une à valider | 8 500 + 8 500 | 17 000 | `CommissionValidationIT.validate_newSaleAfterAValidation_validatesOnlyTheNewCommission` | ☐ | — |
| 3b | Vente annulée seule | 1 vente annulée | vendeuse absente de la liste | `CommissionValidationIT` (cas existants de COM-03) | ☐ | — |
| 4 | Gros montants | 38 450 000, commission 1 922 500 | rien n'est coupé ni superposé à 1366, 1120 et 390 px | — | — | ✅ main |
| 5 | Droits | inchangés : `/commissions/sellers` à l'administrateur | 401, 403 | tests existants de COM-03 | ☐ | — |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration. Les totaux affichés
  (478 000 et 396 000) sont ceux de la table `commissions`.
- Cas 4 : réponse du serveur remplacée par de gros montants. Premier essai raté (carte écrasée), corrigé.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune ouverte.
