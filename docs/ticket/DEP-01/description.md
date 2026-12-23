# DEP-01 · Dépenses internes

> Ticket GitHub [#265](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/265) · Demandé par And-Matia le 22/12/2026, pour la mise en service du 23/12/2026 · Version visée : v1.3.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse ou administrateur, je veux noter les dépenses internes (déjeuner, logistique, fournitures…) afin
que l'argent sorti de la caisse soit expliqué à la clôture.

## Critères d'acceptation

1. L'administrateur et la vendeuse enregistrent une dépense sur la journée ouverte : montant, catégorie, motif, moyen de
   paiement, caisse, et à qui (facultatif).
2. Une dépense en espèces est déduite des espèces attendues de sa caisse à la clôture ; MVola, Orange Money et carte ne
   changent rien à la caisse.
3. Une dépense ne se supprime pas : seul l'administrateur l'annule, avec un motif, tant que la journée est ouverte.
4. La liste, le total, le total en espèces et le total par catégorie sont visibles sur une période, et exportables en
   Excel et PDF.
5. Chaque enregistrement et chaque annulation est écrit au journal. Le chiffre d'affaires ne change pas.

## Choix par défaut, à confirmer par le client

- Pas de plafond ni de validation par l'administrateur.
- La vendeuse voit toutes les dépenses, y compris le total du mois.

## Hors périmètre

- Photo du reçu, fond de caisse d'ouverture, dépense saisie sur une journée passée.

## Dépend de

- [JR-06](../JR-06/description.md) · Verrouillage de la clôture et caisse du jour
- [JNL-01](../JNL-01/description.md) · Journal des opérations
