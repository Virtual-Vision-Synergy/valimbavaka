# Scénario de test — PRD-06 · Reporter le coût d'un lot sur la fiche du produit

Statut : tests automatiques passés en CI le 28/12/2026 · Vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Coût différent | fiche 4 000 Ar, lot 6 000 Ar | les deux montants, puis la fiche passe à 6 000 Ar | `lot-cost-offer.spec.ts` « montre les deux coûts, puis met à jour la fiche » | ✅ | ✅ main |
| 2 | Fiche sans coût | — | coût du lot proposé | `lot-cost-offer.spec.ts` « propose le coût du lot en ariary entiers, aussi quand la fiche n’a pas de coût » | ✅ | — |
| 3 | Rien à proposer | même coût, lot en cours, annulé, matière sans coût | aucun encadré | `lot-cost-offer.spec.ts` « ne propose rien » | ✅ | — |
| 4 | Lot suivi d'un plus récent | LOT-00001 à 5 400 Ar, LOT-00002 à 6 000 Ar | proposition sur le LOT-00002 seulement | `ProductionCostServiceImplTest.getBatchCost_newerBatchOfTheArticle_isNotTheLatest`, `ProductionCostIT.getBatchCost_twoBatchesOfTheArticle_onlyTheLastOneIsTheLatest` | ✅ | ✅ main |
| 5 | Lot annulé | — | n'est plus le dernier | `ProductionCostServiceImplTest.getBatchCost_cancelledBatch_isNotTheLatest` | ✅ | — |
| 6 | Lot terminé depuis la liste | LOT-00003, administrateur | proposition affichée aussitôt | `production-page-status.spec.ts` « après un lot terminé, propose à l’administrateur le coût du lot pour la fiche (PRD-06) » | ✅ | ✅ main |
| 7 | Vendeuse | — | aucun encadré, montants vides, 403 sur la fiche | `production-lot-page.spec.ts` « propose à l’administrateur seul de reporter le coût du lot sur la fiche (PRD-06) », `ProductionCostIT.getBatchCost_seller_seesQuantitiesButNoCost` | ✅ | ✅ main |
| 8 | Vente après la mise à jour | 1 savon | la vente garde 6 000 Ar, les anciennes 4 000 Ar | — | — | ✅ main |
| 9 | Hors ligne | — | la saisie attend le réseau | `lot-cost-offer.spec.ts` « hors ligne, dit que la saisie attend le réseau » | ✅ | — |
| 10 | Refus du serveur | 403 | message, la proposition reste | `lot-cost-offer.spec.ts` « garde la proposition si le serveur refuse » | ✅ | — |
| 11 | Téléphone | 390 px | page entière, sans défiler sur le côté | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 28/12/2026 : application réelle et PostgreSQL 16, administrateur et vendeuse, 1 366 px et 390 px.
- Tests automatiques : passés en CI le 28/12/2026 (PR #361).
