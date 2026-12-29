# PRO-05 · Promotion pour les commandes à livrer

> Ticket GitHub [#375](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/375) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux choisir le canal « Livraison » dans une promotion, afin que le prix baissé
s'applique aussi aux commandes que le livreur encaisse.

## Le problème

- Le serveur applique déjà les promotions du canal Livraison à une commande à livrer, mais le formulaire ne propose que
  Boutique, Facebook et Téléphone.
- Le journal affichait un code brut pour un écart de clôture vérifié (JR-11).

## Critères d'acceptation

1. Le formulaire propose Boutique, Facebook, Téléphone et Livraison ; Livraison n'est pas cochée d'office.
2. Une promotion sur le seul canal Livraison s'enregistre et sa fiche l'affiche.
3. La caisse n'est pas concernée : elle ne vend pas sur ce canal.
4. Au journal, un écart de clôture s'appelle « Écart à vérifier ».

## Choix

- Livraison reste décochée : aucune promotion existante ne change.

## Dépend de

- [PRO-01](../PRO-01/description.md), [LIV-01](../LIV-01/description.md)
