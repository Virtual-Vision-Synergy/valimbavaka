# Scénario de test — JNL-04 · Journal à l'heure de Madagascar

Statut : tests automatiques à lancer en CI · [description](description.md) · [guide](guide.md)

- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application.

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Heure affichée | opération à 08:30 UTC | « 19/10/2026 11:30:00 » | `journal-list-page.spec.ts` « should show who did what, with a translated action » | ☐ | ✅ main |
| 2 | Bornes du jour | 29/10/2026 | de 28/10 21:00Z inclus à 29/10 21:00Z exclu | `JournalServiceImplTest.getEntries_withDate_queriesTheDayOfTheStoreOldestFirst` | ☐ | ☐ |
| 2b | Jour par défaut | ouverture de la page | jour de la boutique | `journal-list-page.spec.ts` « should list today's operations of the store by default » | ☐ | ✅ main |
| 2c | API bout en bout | administrateur, jour courant | 200 | `JournalSecurityIT.getEntries_withTodaysDate_listsTodaysOperationsOldestFirst` | ☐ | ☐ |
| 3 | Texte d'une livraison | tournée du 09/11/2026 | « tournée du 09/11/2026 (arrêt 3) » | `DeliveryOrderServiceImplTest` | ☐ | ☐ |
| 3b | Texte d'un shooting | retour à 13:59 UTC | « retour prévu le JJ/MM/AAAA 16:59 » | à la main | — | ☐ |

## Résultat de l'exécution

- Tests automatiques : à lancer en CI.
- À la main le 24/12/2026, sur une base de démonstration, avec un navigateur réglé sur un autre fuseau : cas ✅ main.
