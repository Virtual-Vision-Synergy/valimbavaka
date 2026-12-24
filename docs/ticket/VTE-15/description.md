# VTE-15 · Caisse en un seul formulaire, espèces avant et après dépenses

> Ticket GitHub [#327](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/327) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.8.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux faire toute la vente sur un seul écran et vérifier avant d'enregistrer, afin d'aller vite
sans me tromper.

## Critères d'acceptation

1. Articles, ticket et paiement sont visibles ensemble : plus d'étapes (remplace le parcours de VTE-11).
2. « Encaisser » ouvre « Vérifiez avant d'enregistrer » : articles, vendeuse, paiements, montant reçu, monnaie à rendre.
3. La vente ne part qu'après « Confirmer la vente ». « Corriger » ou Échap revient au formulaire, rien n'est perdu.
4. S'il manque la vendeuse ou le montant reçu, « Encaisser » amène au champ à remplir et la fenêtre ne s'ouvre pas.
5. Au clavier : F12 ouvre la vérification, F12 confirme, F12 passe à la vente suivante.
6. Page Ventes : « Total encaissé » en premier, puis « Espèces avant dépenses » et « Espèces après dépenses ».

## Règles

- « Espèces après dépenses » retire seulement les dépenses payées en espèces. Le fond de caisse et les décaissements n'y
  sont pas : le contenu du tiroir se lit à la clôture.
- Avec un filtre de vendeuse ou de canal, les dépenses ne sont pas comparables : seule la tuile « Espèces » reste.
