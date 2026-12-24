# Scénario de test — VTE-15 · Caisse en un seul formulaire, espèces avant et après dépenses

Statut : tests automatiques verts en CI le 24/12/2026 · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte, articles en stock, une vendeuse et un administrateur ; une dépense de 20 000 Ar payée en espèces.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Un seul écran | ouverture de la caisse | articles, ticket et paiement visibles, pas de fenêtre | `pos-page.spec.ts` « articles, ticket et paiement sont sur le même écran » | ✅ | ✅ main |
| 2 | Vérifier puis corriger | savon, carte, « Encaisser », « Corriger » | rien d'enregistré, ticket gardé | `pos-page.spec.ts` « « Encaisser » demande de vérifier… » | ✅ | ✅ main |
| 3 | Montant reçu vide | espèces, « Encaisser » | curseur dans « Montant reçu » | `pos-page.spec.ts` « sans montant reçu… » | ✅ | ✅ main |
| 4 | Vendeuse absente | administrateur, MVola | message et curseur sur la vendeuse | `pos-page.spec.ts` « sans vendeuse… » | ✅ | — |
| 5 | Contenu de la fenêtre | 8 500 dus, 10 000 reçus | à rendre 1 500 | `pos-check.spec.ts` « montre les articles… » | ✅ | ✅ main |
| 6 | Paiement partagé | 3 000 MVola, 5 500 espèces | chaque part, rappel de vérifier MVola | `pos-check.spec.ts` « en paiement partagé… » | ✅ | ✅ main |
| 7 | F12 trois fois | vente MVola | vérification, une seule vente, vente suivante | `pos-page.spec.ts` « F12 ouvre la vérification… » | ✅ | ✅ main |
| 8 | Touche restée enfoncée | F12 ou Entrée maintenue | rien d'enregistré | `pos-page.spec.ts` « F12 maintenu… », `pos-check.spec.ts` « F12 confirme une fois… » | ✅ | — |
| 9 | Ticket vide | F12 | message, pas de fenêtre | `pos-page.spec.ts` « F12 sur un ticket vide… » | ✅ | — |
| 10 | Ticket figé pendant la vérification | +, −, F8 | aucune modification | `pos-page.spec.ts` « +, − et F8 ne changent pas… » | ✅ | — |
| 11 | Envoi en cours | réseau lent | boutons bloqués, « Enregistrement… » | `pos-check.spec.ts` « ne change plus rien pendant l'envoi » | ✅ | — |
| 12 | Espèces avant et après | 1 048 000 encaissés, 20 000 dépensés | 1 048 000, puis 1 028 000 ; total en premier | `day-payments.spec.ts` « donne les espèces avant et après… » | ✅ | ✅ main |
| 13 | Filtre vendeuse | une seule vendeuse | seulement les espèces encaissées | `day-payments.spec.ts` « sans dépenses comparables… » | ✅ | — |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration ; écrans vus à 1366 × 657,
  1707 × 860, 1100 et 390 px. Pas encore vu sur un vrai téléphone.
- Tests automatiques : verts en CI le 24/12/2026 (PR #329, commit `a1cb60e4`, « Frontend (Angular) »).

## Anomalies

- Aucune ouverte.
