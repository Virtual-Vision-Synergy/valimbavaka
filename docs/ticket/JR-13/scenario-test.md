# Scénario de test — JR-13 · Écart de stock exact et écrans vérifiés un par un

[description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Vente après le comptage | compté 10 sur 10, puis 3 vendus | écart 0, pas +3 | `DayClosingServiceImplTest.getClosing_saleAfterTheCount_keepsTheGapMeasuredAtTheCount` | ✅ | ✅ main |
| 2 | Écart du comptage au tableau de bord | manque 3 au comptage | −3, 1 article | `DashboardServiceImplTest.getDashboard_countedLine_takesTheGapOfTheCountInsteadOfTheSystemStock` | ✅ | ✅ main |
| 3 | Manque et surplus | −2 à la boutique, +3 au salon | manque −2, surplus +3, 1 article | `DashboardServiceImplTest.getDashboard_sameArticleShortInTwoLocations_sumsUnitsButCountsTheArticleOnce` | ✅ | ✅ main |
| 4 | Journée verrouillée | −2 et +3 figés | manque −2, surplus +3 | `DashboardServiceImplTest.getDashboard_closedDay_keepsTheGapsFrozenByTheLockWithoutReadingTheCurrentStock` | ✅ | — |
| 5 | Affichage | −3 et +3 | « −3 / +3 », « À justifier » | `dashboard-kpis.spec.ts` « montre les manques et les surplus quand ils se compensent » | ✅ | — |
| 6 | Montants du journal | 486500 | 486 500 Ar | `ClosingCashFreezerTest`, `DayClosingCashIT` | ✅ | — |
| 7 | Contraste et structure | 23 écrans, clair, sombre et téléphone | aucune erreur WCAG AA | axe-core sur l'application lancée | — | ✅ main |
| 8 | « Annuler » au téléphone | 390 px | bouton entier, sans défiler | — | — | ✅ main |

## Parcours complet joué par l'API (24/12/2026)

Stock de chaque emplacement et théorique de la clôture comparés à un calcul indépendant après chaque étape :

- Réception à coût 0, correction, annulation ; transferts, retour ; production ; bon de réapprovisionnement reçu.
- Ventes en espèces, MVola, partagée en 3 modes, promotion automatique, code promo, remise spéciale, article offert ;
  refus : code inconnu, stock insuffisant, quantité 0, remise et article offert par une vendeuse.
- Avoir du jour et de la veille, double avoir refusé ; prestation et annulation ; shooting rendu avec un article cassé.
- Livraison livrée, en échec, annulée ; dépenses et décaissements avec annulation ; inventaire de l'entrepôt avec écart.
- Comptage, motifs obligatoires, fond gardé, remise partielle, verrouillage, refus après verrouillage, exports.
- Lendemain : ouverture, fond de 97 500 dont 47 500 pas encore remis, remise du matin, veille inchangée.
- Vente sans réseau au téléphone, envoyée seule au retour du réseau.

## Résultat de l'exécution

- À la main : application réelle et PostgreSQL 16 sur une base neuve. Aucun écart de stock ni de montant entre la
  clôture, le suivi, le tableau de bord, les rapports, les factures, les canaux et les commissions.
- Tests automatiques : verts en CI sur la PR #333, le 24/12/2026.
- Analyse Qodana : les 10 avertissements restants sont corrigés dans une PR à part, sans changement de comportement.

## Anomalies

- Ordre des titres sur Promotions et Production (un niveau sauté) : sans effet à l'écran, à reprendre plus tard.
