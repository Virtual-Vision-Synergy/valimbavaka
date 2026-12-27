# Scénario de test — VTE-17 · Net du jour toujours juste

[description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Date vidée | 23/12, 55 000 vendus, 10 000 dépensés | la date revient, net 45 000 Ar | `sales-page-net.spec.ts` « même date vidée » | ✅ | ✅ main |
| 2 | Date effacée dans le calendrier | bouton « Effacer » du navigateur | la date revient | `date-input.spec.ts` « reprend la date affichée quand on la vide » | ✅ | ✅ main |
| 3 | Vidé et quitté d'un seul coup | touche rapide | le champ n'est pas vide | même test | ✅ | ✅ main |
| 4 | Champ facultatif | sans `keepDate` | vider transmet toujours une valeur vide | `date-input.spec.ts` « transmet une valeur vide » | ✅ | — |
| 5 | Dépenses non lues | réseau coupé | « — », message, puis 45 000 Ar après « Réessayer » | `sales-page-net.spec.ts` « quand leur lecture échoue » | ✅ | ✅ main |
| 6 | Dépenses en cours de lecture | réseau lent | « — », pas de message | `day-payments.spec.ts` « tant que les dépenses manquent » | ✅ | — |
| 7 | Une vendeuse choisie | Hanta, 55 000 Ar | « Net des ventes », sans dépenses | `day-payments.spec.ts` « ne dit pas « du jour » » | ✅ | ✅ main |
| 8 | Total des ventes non lu | réseau coupé | pas de chiffre d'avant, « Réessayer » | `sales-page-net.spec.ts` « ne garde pas les ventes d’avant » | ✅ | — |
| 9 | Vue de la vendeuse | dépenses 12 500 Ar | retirées aussi pour elle | `sales-page-net.spec.ts` « y compris pour une vendeuse » | ✅ | — |
| 10 | Livraisons | date vidée | la date revient | `date-input.spec.ts` (même option) | ✅ | ✅ main |
| 11 | Clôture | date vidée sur un jour passé | revient à aujourd'hui, comme avant | `closing-day-tools.spec.ts` « revient à aujourd'hui » | ✅ | — |
| 12 | Téléphone | 390 px | rien ne dépasse | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 27/12/2026 : application réelle et PostgreSQL 16, compte administrateur, 1 366 px et 390 px. Le premier
  passage a montré un champ resté vide quand on le quitte très vite ; corrigé puis rejoué.
- Tests automatiques : passés en CI le 27/12/2026 (PR #350).
