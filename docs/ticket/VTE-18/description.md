# VTE-18 · Ventes faites sans réseau au bon prix

> Ticket GitHub [#364](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/364) · Demandé par And-Matia le 28/12/2026 · Correctif de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux qu'une vente faite sans réseau soit enregistrée avec les promotions du moment où la
cliente a payé, afin de ne pas avoir une vente refusée ou un écart à la clôture.

## Le problème

Une vente faite sans réseau est recalculée au moment où le serveur la reçoit. Si le code promo est terminé
entre-temps, elle est refusée alors que l'argent est dans la caisse. Si une promotion automatique est terminée ou si
un prix a changé, elle est enregistrée à un autre montant, sans que personne ne le sache.

## Critères d'acceptation

1. Une vente envoyée après une coupure prend les promotions du moment de la saisie, même terminées ou arrêtées depuis.
2. La limite d'utilisation d'un code atteinte entre-temps ne bloque pas la vente ; l'utilisation est comptée.
3. Une vente faite en ligne garde toutes les règles d'avant.
4. Si le total du serveur diffère du total affiché, la vente est au prix du serveur, le poste prévient et le journal
   dit l'écart.

## Hors périmètre

- Le prix de l'article reste celui du serveur : garder celui affiché laisserait un poste fixer un prix.
- Une promotion automatique dont la limite est atteinte pendant la coupure ne s'applique pas : l'écart est signalé.
- Une promotion modifiée (et non arrêtée) pendant la coupure s'applique telle qu'elle est devenue.
