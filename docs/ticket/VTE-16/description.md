# VTE-16 · Une vente ne s'enregistre plus deux fois

> Ticket GitHub [#344](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/344) · Demandé par And-Matia le 26/12/2026 · Correctif 2 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux recharger la page sans risque quand l'envoi d'une vente est long, afin que la vente soit
enregistrée une seule fois.

## Le problème

Le réseau est lent. La vendeuse appuie sur « Encaisser », ne voit rien venir, recharge la page et ressaisit la vente.
Le serveur avait déjà la première : deux ventes sont créées et le stock sort deux fois.

## Critères d'acceptation

1. Une saisie est gardée sur le poste dès son envoi et effacée à la réponse du serveur.
2. Après un rechargement, elle repart toute seule avec la même clé ; le serveur ne l'enregistre qu'une fois.
3. La caisse dit que la vente est en cours d'envoi, puis donne son numéro et son montant.
4. Une saisie refusée après le rechargement reste « à traiter », comme une saisie hors ligne.
5. Les autres saisies qui passent par la file (dépenses, réceptions, décaissements) sont protégées de la même façon.
6. Un poste qui ne peut rien garder (stockage plein, navigation privée) continue à vendre.

## Hors périmètre

- Deux personnes qui saisissent la même vente sur deux postes.
- Une page rechargée avant d'avoir appuyé sur « Enregistrer » : le ticket en cours n'est pas gardé.
