# Scénario de test — ART-09 · Archiver un article qu'on ne vend plus

Statut : tests automatiques passés en CI le 28/12/2026 · Vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Archiver sans stock | total 0 | confirmation, puis article archivé | `article-archive.spec.ts` « should archive an article without stock once confirmed » | ✅ | — |
| 2 | Archiver avec du stock | Baume à lèvres, 68 u. | la confirmation annonce 68 u. | `article-archive.spec.ts` « should say how much stock is left before archiving » | ✅ | ✅ main |
| 3 | Annuler | — | rien n'est envoyé | `article-archive.spec.ts` « should send nothing when cancelled » | ✅ | ✅ main |
| 4 | Réactiver | — | de retour dans la caisse | `article-archive.spec.ts` « should bring an archived article back » | ✅ | ✅ main |
| 5 | Refus du serveur | article inconnu (404) | message avec la raison, fiche inchangée | `article-archive.spec.ts` « should say why the article was not changed » | ✅ | ✅ main (API) |
| 6 | Droits | vendeuse, sans jeton | pas de bouton ; 403 et 401 | `article-detail-page.spec.ts` « should let only the administrator archive the article » | ✅ | ✅ main |
| 7 | Fiche archivée | — | mention « Archivé », pas de « Nouveau lot » | `article-detail-page.spec.ts` « should say that an archived article is no longer sold, and offer no new batch » | ✅ | ✅ main |
| 8 | Liste | Actifs, Archivés, Tous statuts | archivés masqués par défaut | `article-list-page.spec.ts` « should hide the archived articles until they are asked for » | ✅ | ✅ main |
| 9 | Export | filtre par défaut | actifs seulement | `article-list-page.export.spec.ts` « télécharge le fichier annoncé par le serveur, sans page ni taille dans l'URL » | ✅ | — |
| 10 | Vente d'un archivé | envoyée directement au serveur | 422 | — | — | ✅ main |
| 11 | Clôture | 18 u. en boutique | l'article est toujours à compter | — | — | ✅ main |
| 12 | Archiver deux fois | — | 200, rien de plus | — | — | ✅ main |
| 13 | Téléphone | 390 px | fiche et dialogue entiers, sans défiler sur le côté | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 28/12/2026 : application réelle et PostgreSQL 16, administrateur et vendeuse, 1 366 px et 390 px.
- Tests automatiques : CI verte sur la PR 359, le 28/12/2026.
