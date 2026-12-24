# Scénario de test — DEP-03 · Décaissement réservé à l'administrateur

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte, un décaissement déjà saisi ; une vendeuse, un livreur et un administrateur.

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Vendeuse et livreur | liste, total, export, saisie, annulation | 403 partout | `WithdrawalIT.withdrawals_notAdministrator_return403` | ☐ | ✅ main |
| 2 | Administrateur | saisie de 15 000 | 201, `DEC-…`, tracé au journal | `WithdrawalIT.recordWithdrawal_administrator_ignoresTheServerFieldsAndTracesIt` | ☐ | ✅ main |
| 3 | Sans jeton | toutes les routes | 401 | `WithdrawalIT.withdrawals_withoutToken_return401` | ☐ | — |
| 4 | Menu | vendeuse, administrateur | absent, présent | `menu.spec.ts` | ☐ | ✅ main |
| 5 | Clôture, vendeuse | 300 000 remis | montant affiché, pas de bouton, phrase « un administrateur » | `day-close-cash.spec.ts` « …without letting her record it (DEP-03) » | ☐ | ✅ main |
| 6 | Clôture, administrateur | tout prendre, 486 500 | attendu 0 | `day-close-cash.spec.ts` « should record the takings handed to the owner… » | ☐ | — |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration ; migration appliquée sur une
  base déjà en v1.7.0.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune ouverte.
