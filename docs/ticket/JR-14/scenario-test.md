# Scénario de test — JR-14 · Fond de caisse gardé à la clôture

[description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Somme calculée | compté 963 420, fond 34 000 | à préparer 929 420 | `closing-float.spec.ts` « should suggest the last float written and prepare the rest » | ✅ | ✅ main |
| 2 | Fond proposé après un soir sans préparation | avant-veille 2 000, veille tout resté (9 000) | 2 000 proposé | `DayClosingPreparationIT.getCash_nothingPreparedYesterday_suggestsTheFloatOfTheLastPreparation` | ✅ | — |
| 3 | Caisse plus petite que le fond habituel | compté 20 000, habituel 34 000 | 20 000 proposé, rien à préparer | `closing-float.spec.ts` « should never suggest more than the counted cash » | ✅ | — |
| 4 | Jamais de fond écrit, ou champ vidé | compté 963 420 | fond à écrire, verrou fermé | `closing-float.spec.ts`, `day-close-lock.spec.ts` « until the kept float is written » | ✅ | ✅ main |
| 5 | Fond illisible ou trop grand | 486 500,01 pour 486 500 | champ en erreur, ni enregistrement ni préparation | `day-close-preparation.spec.ts` « should refuse a float larger than the counted cash » | ✅ | ✅ main |
| 6 | Tout reste | fond = compté | rien à préparer, verrou ouvert | `closing-cash-state.spec.ts` « should wait for the kept float », `day-close-lock.spec.ts` | ✅ | ✅ main |
| 7 | Reste non préparé | fond proposé 50 000 | verrou fermé, caisse nommée | `day-close-lock.spec.ts` « until the rest is prepared for the owner » | ✅ | ✅ main |
| 8 | Préparer | compté 486 500, fond 50 000 | 436 500 envoyés avec le comptage | `day-close-preparation.spec.ts` « should propose the last float kept » | ✅ | ✅ main |
| 9 | Fond tapé puis comptage enregistré | fond 80 | 80 reste affiché ; oublié pour une autre journée | `closing-cash-state.spec.ts` « should keep the typed float » | ✅ | ✅ main |
| 10 | Préparation annulée | 436 500 annulés | champ de nouveau ouvert | `day-close-preparation.spec.ts` | ✅ | ✅ main |
| 11 | Téléphone | 390 px | carte entière, sans défiler sur le côté | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 26/12/2026 : application réelle et PostgreSQL 16, compte vendeuse, 63 000 comptés, fond de 34 000,
  29 000 préparés puis annulés, à 1366 px et à 390 px.
- Tests automatiques : verts en CI sur la PR #341, le 26/12/2026.
