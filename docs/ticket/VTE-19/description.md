# VTE-19 · Caisse : quantités au kilo et ticket gardé

> Ticket GitHub [#376](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/376) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux taper 1,5 kg et retrouver mon ticket si je quitte la caisse, afin de ne pas vendre une
mauvaise quantité ni tout retaper.

## Le problème

- « 1,5 » tapé en quantité devenait 15 : dix fois trop vendu si personne ne regarde le total.
- Un article au kilo ou au litre ne se vendait qu'en quantités entières.
- Quitter la caisse ou recharger la page effaçait le ticket sans prévenir.
- Un ticket mis en attente perdait son paiement partagé.
- Deux articles par rangée sur un portable de 1366 px.

## Critères d'acceptation

1. Au kilo ou au litre, la quantité accepte 3 décimales, avec une virgule ou un point.
2. À la pièce, une fraction ne change rien et l'écran dit pourquoi.
3. Le stock limite toujours la quantité ; sous 1 kg, un appui ajoute ce qui reste.
4. Quitter la caisse ou recharger met le ticket en attente et le dit ; un ticket vide ne laisse rien.
5. Pendant l'envoi d'une vente, rien n'est gardé.
6. Un ticket repris retrouve son paiement partagé.
7. Trois articles par rangée à 1366 px, deux au téléphone.

## Choix

- Garder le ticket plutôt que demander « Quitter ? » : une question se valide sans lire, un ticket gardé se retrouve.
- Une quantité pesée compte pour un article dans « Voir le ticket (2 articles) ».

## Dépend de

- [VTE-06](../VTE-06/description.md), [VTE-05](../VTE-05/description.md), [VTE-11](../VTE-11/description.md)
