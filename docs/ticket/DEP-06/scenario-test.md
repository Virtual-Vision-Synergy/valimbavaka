# Scénario de test — DEP-06 · Décaissement et clôture : écran à jour, lisible au téléphone

Statut : tests automatiques passés en CI le 29/12/2026 (PR #380) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Deux comptes ; journée ouverte la plus ancienne ; téléphone de 390 px.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Deux préparations | collègue : 20 000, moi : 137 400 | refus, puis « DEC-0012 · Préparé −20 000 Ar » | `day-close-preparation.spec.ts` « should say why the server refuses and show what a colleague prepared (DEP-06) » | ✅ | ✅ main |
| 2 | Décaissement direct refusé | journée clôturée | saisie gardée, caisse relue | `withdrawal-form.spec.ts` « garde la saisie, affiche le refus du serveur et fait relire la caisse » | ✅ | — |
| 3 | Date de réception | 21:30 UTC le 26 | « Reçu le 27/12/2026 00:30 » | `withdrawals-page.spec.ts` « dit quand l'argent a été reçu, à l'heure de Madagascar, et par qui (DEP-06) » | ✅ | ✅ main |
| 3b | Décaissement direct | sans confirmation | aucune ligne « Reçu le » | `withdrawals-page.spec.ts` | ✅ | ✅ main |
| 4 | Liste au téléphone | 390 px | fiches, aucun défilement de côté | — | — | ✅ main |
| 5 | Clôture au téléphone | 390 px | 118 px par article au lieu de 243 | — | — | ✅ main |
| 5b | Article en écart ou stock bougé | motif à choisir | motif et message sur toute la largeur | — | — | — |
| 6 | Droits | 401, 403 | inchangés | tests de DEP-04 | ✅ | — |

## Résultat de l'exécution

- 29/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration. Deux comptes ouverts en même
  temps ; décaissements et clôture contrôlés à 390 px.
- Tests automatiques : passés en CI le 29/12/2026 (PR #380).

## Anomalies

- Aucune.
