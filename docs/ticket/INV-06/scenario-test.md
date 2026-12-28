# Scénario de test — INV-06 · Un inventaire s'ouvre le jour du comptage

Statut : tests automatiques passés en CI le 28/12/2026 · Vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Date du jour | 08/11 à 01:30, heure de Tananarive | session ouverte | `InventoryOpeningPolicyTest.check_allScopeToday_returnsOpeningWithResponsibleName` | ✅ | ✅ main |
| 2 | Lendemain | 29/12 le 28/12 | 422, les deux dates citées | `InventoryOpeningPolicyTest.check_countDateTomorrow_throwsBusinessExceptionWithBothDates`, `InventoryOpeningIT.openSession_countDateTomorrow_returns422` | ✅ | ✅ main |
| 3 | Erreur de mois | 27/01/2027 | 422 | même règle | — | ✅ main |
| 4 | Veille | 27/12 | 422 | `InventoryOpeningPolicyTest.check_countDateYesterday_throwsBusinessException`, `InventoryOpeningIT.openSession_countDateYesterday_returns422` | ✅ | ✅ main |
| 5 | Formulaire | Boutique | aucune date à saisir, avertissement sur les ventes | `inventory-open-page.spec.ts` « should count today, and say that the articles stop being sold » | ✅ | ✅ main |
| 6 | Envoi | Boutique, une gamme | la date du jour part avec le reste | `inventory-open-page.spec.ts` « should open the session with the four fields » | ✅ | ✅ main |
| 7 | Blocage des ventes | session du jour | inchangé | `InventorySaleHoldIT` | ✅ | — |
| 8 | Téléphone | 390 px | formulaire entier, sans défiler sur le côté | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 28/12/2026 : application réelle et PostgreSQL 16, compte administrateur, 1 366 px et 390 px.
- Tests automatiques : CI verte sur la PR 357, le 28/12/2026.
