# LIV-10 · Tournée : arrêt au choix et compteurs justes

> Ticket GitHub [#369](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/369) · Demandé par And-Matia le 28/12/2026 · Lot 3 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que livreur, je veux enregistrer mes arrêts dans l'ordre où je les fais et lire le bon montant encaissé, afin
de rendre des comptes justes le soir.

## Le problème

Le livreur ne peut enregistrer que le premier arrêt de sa liste. « Encaissé » garde le montant d'une vente annulée par
un avoir, alors que la clôture ne l'attend plus. La clôture affiche toutes les livraisons soldées alors qu'une commande
d'hier reste à livrer.

## Critères d'acceptation

1. Le livreur peut faire n'importe quel arrêt restant avant les autres ; ensuite, l'ordre de la tournée reprend.
2. « Encaissé » et l'argent à rapporter ne comptent plus une livraison dont la vente a été annulée ou a reçu un avoir,
   comme à la clôture ; l'historique dit « Vente annulée ».
3. La clôture, l'écran du jour et le tableau de bord comptent aussi les commandes en retard.

## Hors périmètre

- Bouton « Livrée » pour l'administrateur, départ en tournée, livraison reprogrammée.
- Le fil d'activité du jour ne montre que les commandes prévues ce jour-là.
- L'historique du livreur garde l'heure de création de la commande.
