# LIV-09 · Livraison : paiement réel, modification et annulation

> Ticket GitHub [#294](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/294) · Demandé par And-Matia le 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que livreur et administrateur, nous voulons dire comment le client a payé, corriger ou annuler une commande et
ne perdre aucune commande en retard, afin que la caisse et la tournée disent ce qui s'est vraiment passé.

## Critères d'acceptation

1. En marquant « livrée », le livreur dit comment le client a payé : Espèces, MVola ou Orange Money. Les espèces
   restent dans sa caisse, le reste va aux autres moyens de paiement.
2. Une application pas encore mise à jour, qui n'envoie rien, garde le comportement d'avant ; la file hors ligne aussi.
3. Tant qu'une commande est « à préparer », l'administrateur change le livreur, le jour, l'adresse et le téléphone.
4. Il peut aussi l'annuler avec un motif. Les articles déjà passés au stock Livraison reviennent à l'entrepôt.
5. Chaque modification et chaque annulation laissent une ligne au journal, sans donnée du client.
6. Une commande d'un jour passé non terminée reste dans la tournée du livreur, en tête, marquée « En retard ».
7. Un échec signalé avant le départ des articles est enregistré : il ne bloque plus sur « Stock insuffisant ».

## Choix par défaut, à confirmer par le client

- La modification et l'annulation sont réservées à l'administrateur ; une annulation est définitive.
- Une commande qui change de livreur ou de jour passe en fin de sa nouvelle tournée.
- Changer le livreur ou le jour ne déplace pas de stock : le stock Livraison est commun à tous les livreurs.

## Hors périmètre

- Modifier les articles ou les prix d'une commande ; paiement partagé entre deux moyens.
- Réserver le stock à la création d'une commande : l'application n'a pas de quantité réservée.

## Dépend de

- [LIV-01](../LIV-01/description.md), [LIV-02](../LIV-02/description.md), [LIV-03](../LIV-03/description.md),
  [LIV-04](../LIV-04/description.md), [LIV-05](../LIV-05/description.md), [LIV-08](../LIV-08/description.md)
- [JR-06](../JR-06/description.md), [JNL-01](../JNL-01/description.md)
