# Scénario de test — SYS-15 · Nombre de lignes par page dans les tableaux

Statut : tests automatiques à lancer en CI · [description](description.md) · [guide](guide.md)

- Statuts : ☐ = non exécuté ; ✅ écran = vu sur le build dans un navigateur, l'API étant simulée.

## Critères

| # | Cas | Exemple | Résultat attendu | Test | Auto | Écran |
|---|---|---|---|---|---|---|
| 1 | Tailles proposées | 142 lignes | 10, 20, 50, 100, libellé « Lignes par page » | `pagination.spec.ts` « propose 10, 20, 50 et 100 lignes, la taille en cours choisie, avec un libellé » | ☐ | ✅ écran |
| 1b | Cartes | promotions | 12, 24, 48, 96 | `page-size.spec.ts` « valide la valeur gardée avec les tailles de la grille » | ☐ | ✅ écran |
| 2 | Une seule lecture | 10 → 50 | « 1–50 sur 142 », un seul signal | `pagination.spec.ts` « change le nombre de lignes et prévient l’écran une seule fois » | ☐ | ✅ écran |
| 2b | Première ligne gardée | page 8 de 10, ligne 71 | page 2 de 50, « 51–100 » | `pagination.spec.ts` « ouvre la page qui contient la première ligne affichée » | ☐ | ✅ écran |
| 2c | Lecture serveur | utilisateurs, 10 → 20 | un appel, `page=1&size=20` | `user-list-page.spec.ts` « should reload once with the chosen number of rows » | ☐ | ☐ |
| 3 | Choix gardé | 50 lignes, puis retour sur la liste | 50 lignes | `page-size.spec.ts` « garde le choix pour la prochaine ouverture de la même liste » | ☐ | ☐ |
| 4a | Journal | 60 opérations, 50 lignes | `size=50`, choix gardé | `journal-list-page.spec.ts` « should reload once with the chosen number of rows and keep it for the next visit » | ☐ | ☐ |
| 4b | Alertes de seuil | 12 alertes | 10 lignes puis 2, titre « 12 articles » | `threshold-alerts.spec.ts` « garde l’ordre du serveur et découpe la liste, le titre comptant toutes les alertes (SYS-15) » | ☐ | ☐ |
| 4c | Réceptions fournisseur | 25 réceptions, 20 lignes | `page=1&size=20` | `recent-receipts.spec.ts` « relit la liste avec le nombre de lignes choisi (SYS-15) » | ☐ | ☐ |
| 4d | Lots de production | 25 lots | « 1–10 sur 25 », puis page 2 | `production-page-status.spec.ts` « ouvre les lots plus anciens, page par page (SYS-15) » | ☐ | ✅ écran |
| 4e | Sorties shooting | 14 sorties | 10 lignes, « 1–10 sur 14 » | `shooting-list.spec.ts` « découpe les longues listes, sans pagination pour une courte (SYS-15) » | ☐ | ☐ |
| 4f | Mouvements d'un article | 34 mouvements | page 2, puis page 1 pour un autre article | `article-movements.spec.ts` « lit la page suivante, puis repart de la première pour un autre article » | ☐ | ✅ écran |
| 4g | Lignes d'inventaire | 60 lignes, article 56 scanné | page 2, curseur sur sa quantité | `inventory-page-lines.spec.ts` « ouvre la page de l’article scanné et place le curseur sur sa quantité » | ☐ | ✅ écran |
| 5 | Compteurs sur tout | 23 articles, 21 sous le seuil | « Tous 23 » avec 20 lignes affichées | `stock-page.spec.ts` « découpe la liste, les compteurs restant sur tout le stock ; un filtre rouvre la page 1 (SYS-15) » | ☐ | ☐ |
| 6 | Plus de 100 lignes | 3 pages | toutes les lignes, dans l'ordre | `all-pages.spec.ts` « lit les pages suivantes et les remet dans l’ordre » | ☐ | ☐ |
| 7 | Largeurs | 1366 px et 390 px | aucun défilement horizontal de la page | à la main | — | ✅ écran |
| 7b | Malgache | langue mg | « Andalana isaky ny pejy » | à la main | — | ☐ |

## Cas limites

| Cas | Exemple | Résultat attendu | Test | Auto |
|---|---|---|---|---|
| Valeur gardée abîmée | « abc », vide, 0, −10, 1000, 12 | taille de départ | `page-size.spec.ts` « ignore la valeur gardée « %s » » | ☐ |
| Stockage local refusé | navigation privée | le choix marche, sans être gardé | `page-size.spec.ts` « fonctionne sans stockage local » | ☐ |
| Dernière page | page 15 sur 15 | « 141–142 sur 142 », suivant inactif | `pagination.spec.ts` « passe à la page suivante, s’arrête à la dernière » | ☐ |
| Liste vide | 0 ligne | « 0–0 sur 0 » | `pagination.spec.ts` « affiche 0–0 sur 0 pour une liste vide » | ☐ |
| Liste qui raccourcit | page 3, il reste 12 lignes | page 2 | `page-slice.spec.ts` « garde la page quand une ligne change, recule quand la liste devient plus courte » | ☐ |
| Liste courte | 10 lignes chargées | pas de pagination | `page-slice.spec.ts` « ne demande pas de pagination quand tout tient sur 10 lignes » | ☐ |
| Une page en échec | page 2 en erreur | erreur, pas de liste incomplète | `all-pages.spec.ts` « échoue si une page manque, plutôt que de rendre une liste incomplète » | ☐ |

## API `GET /api/v1/articles/{articleId}/movements`

| Cas | Résultat attendu | Test | Auto |
|---|---|---|---|
| Plus d'une page | total complet, le plus récent d'abord | `ArticleOverviewIT.getMovements_moreThanOnePage_countsAllAndStartsWithTheMostRecent` | ☐ |
| Sans jeton | 401 | `ArticleOverviewIT.getMovements_withoutToken_returns401` | ☐ |
| Livreur | 403 | `ArticleOverviewIT.getMovements_byDeliveryDriver_returns403` | ☐ |
| Article inconnu | 404, aucun mouvement lu | `ArticleOverviewIT.getMovements_unknownArticle_returns404`, `ArticleOverviewServiceImplTest.getMovements_unknownArticle_throwsNotFoundWithoutReadingTheMovements` | ☐ |
| `size` = 101 | 422 | `ArticleOverviewIT.getMovements_sizeAbove100_returns422` | ☐ |

## Recette 🧪

1. Articles : choisir 50 lignes, ouvrir une fiche, revenir : 50 lignes. Fermer et rouvrir le navigateur : idem.
2. Stocks : aller en page 2, choisir « Sous le seuil » : la page 1 s'ouvre, les compteurs ne changent pas.
3. Inventaire de plus de 50 articles : scanner un article de la dernière page, saisir sa quantité, vérifier le bilan.
4. Production : créer un lot depuis la page 2 de la liste : la page 1 s'ouvre avec le nouveau lot.

## Résultat de l'exécution

- Tests automatiques : à lancer en CI.
- À l'écran le 24/12/2026, sur le build, API simulée, à 1366 px et 390 px : cas ✅ écran, sur les pages articles,
  fiche article, stocks, production, inventaire, journal et promotions. Les autres listes n'ont pas été ouvertes.
