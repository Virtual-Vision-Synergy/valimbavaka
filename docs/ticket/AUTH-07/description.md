# AUTH-07 · Sessions, renvois hors ligne et suivi des livraisons

> Ticket GitHub [#382](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/382) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux qu'un compte coupé le reste, qu'un renvoi ne crée jamais de doublon et que les retards se voient,
afin de faire confiance aux chiffres du jour.

## Le problème

- La session d'un compte désactivé repart quand on le réactive.
- Deux onglets qui renouvellent la session en même temps : l'un peut être déconnecté.
- Serveur arrêté juste après un enregistrement : un renvoi tardif crée un doublon.
- L'historique du livreur montre l'heure de saisie.
- Le suivi du jour cache les commandes en retard.
- Un export refusé ne dit pas pourquoi.

## Critères d'acceptation

1. Désactiver un compte ferme toutes ses sessions ; après réactivation, il faut se reconnecter.
2. Le remplacement du jeton est une seule opération en base.
3. Dépense, réception, décaissement et prestation gardent la clé d'envoi : un renvoi, même tardif, rend le premier enregistrement.
4. L'historique du livreur montre l'heure de la livraison ou de l'échec et trie dessus.
5. Une commande d'un jour passé encore à livrer porte « En retard » avec sa date.
6. Un export refusé affiche la raison du serveur.

## Choix

- Le blocage après cinq mots de passe faux n'a pas changé.
- Un jeton remplacé reste accepté 30 secondes (deux onglets) : réglage `vvs.auth.refresh-grace`, inchangé.
- Dix places sur trente sont gardées aux retards dans le suivi du jour.

## Dépend de

- [AUTH-01](../AUTH-01/description.md), [VTE-12](../VTE-12/description.md), [LIV-10](../LIV-10/description.md)
