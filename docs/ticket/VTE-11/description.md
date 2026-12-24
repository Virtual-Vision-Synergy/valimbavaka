# VTE-11 · Caisse en 3 étapes

> Ticket GitHub [#287](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/287) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.6.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux faire une chose à la fois (les articles, puis le paiement, puis la monnaie à rendre), afin
de ne pas me tromper devant la cliente.

## Critères d'acceptation

1. Étape « Articles » : la quantité se tape ou se règle avec − et +, une corbeille retire la ligne, « Vider » demande
   confirmation. La vendeuse est obligatoire pour continuer.
2. Étape « Paiement » : mode de règlement, montant reçu, billets proposés, monnaie à rendre. En MVola, Orange Money ou
   carte, l'écran rappelle de vérifier que l'argent est arrivé.
3. Étape « Terminé » : la monnaie à rendre en grand, le reçu, « Nouvelle vente » et quoi faire en cas d'erreur.
4. « Modifier les articles » (ou Échap) revient en arrière sans rien perdre : lignes, mode et montant reçu.
5. Un refus du serveur reste à l'écran, nomme l'article qui manque et garde le ticket.
6. F12 fait avancer d'une seule étape, même maintenu enfoncé.
7. L'écran tient sans défilement horizontal à 1366 × 657 et à 390 × 664.

## Choix par défaut, à confirmer par le client

- Une vente enregistrée ne se modifie pas : l'administrateur l'annule par un avoir (règle inchangée).
- La référence de la transaction MVola n'est pas demandée.

## Hors périmètre

- Annulation d'une vente par une vendeuse ; contrôle du solde MVola à la clôture.

## Dépend de

- [VTE-02](../VTE-02/description.md) à [VTE-06](../VTE-06/description.md), [VTE-10](../VTE-10/description.md)
