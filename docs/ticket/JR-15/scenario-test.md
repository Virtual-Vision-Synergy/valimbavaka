# Scénario de test — JR-15 · Clôturer d'abord la journée restée ouverte

[description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Verrouiller aujourd'hui, veille ouverte | 25/12 ouvert, le 26/12 | 409, la journée est nommée | `DayClosingOlderDayIT.lockAndPrepare_yesterdayLeftOpen_return409NamingIt` | ✅ | ✅ main |
| 2 | Préparer un décaissement, veille ouverte | compté 9 000, préparé 7 000 | 409, rien d'enregistré | même test | ✅ | — |
| 3 | Journée à clôturer annoncée | veille ouverte | `blockingDate` et `unclosedDay` = veille ; `null` pour la veille elle-même | `DayClosingOlderDayIT.checklistAndOpening_yesterdayLeftOpen_nameTheDayToCloseFirst` | ✅ | ✅ main |
| 4 | Journée plus récente déjà clôturée | 24 ouvert, 25 clôturé, le 26 | signalée, ne bloque pas | `DayClosingOlderDayIT.checklist_laterDayAlreadyClosed_blocksNothing` | ✅ | — |
| 5 | Règle du service | veille ouverte ou non | conflit, ou journée verrouillée en écriture | `BusinessDayServiceImplTest.lockDayToClose_*` | ✅ | — |
| 6 | Écran de clôture | mardi 10/11 ouvert | verrou fermé, message, bouton vers la journée | `day-close-lock.spec.ts` « should wait for an older day left open » | ✅ | ✅ main |
| 7 | Bouton de préparation | vendeuse, 485 000 comptés | bouton fermé, raison écrite | `day-close-lock.spec.ts` « should not prepare the cash of the owner » | ✅ | ✅ main |
| 8 | Journée signalée qui ne bloque pas | 08/11 | verrou ouvert, bandeau d'avant | `day-close-lock.spec.ts` « when the forgotten day blocks nothing » | ✅ | — |
| 9 | Rappel du matin | veille ouverte | bandeau et lien vers la clôture | `day-open-page.spec.ts` « rappelle dès le matin » | ✅ | ✅ main |
| 10 | Clôture de la veille puis du jour | veille 63 000, fond 34 000 | aujourd'hui attend 34 000 au lieu de 48 000 | — | — | ✅ main |
| 11 | Téléphone | 390 px, ouverture | bandeau entier, sans défiler sur le côté | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 26/12/2026 : application réelle et PostgreSQL 16, compte vendeuse, journée du 25/12 laissée ouverte,
  journée du 26/12 ouverte, veille préparée et verrouillée depuis le bandeau, puis retour à aujourd'hui.
- Tests automatiques : verts dans la CI de la PR 343, le 26/12/2026.
