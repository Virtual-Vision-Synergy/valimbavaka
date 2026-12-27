# AUTH-06 · Déconnexion qui tient sans réseau

> Ticket GitHub [#351](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/351) · Demandé par And-Matia le 27/12/2026 · Correctif 5 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux que ma session reste fermée après « Déconnexion », même si le réseau coupe, afin que
personne ne vende à mon nom.

## Le problème

Hanta se déconnecte pendant une coupure du Wi-Fi. L'écran de connexion s'affiche, mais le serveur n'a rien reçu : au
retour du réseau, la session de Hanta se rouvre seule.

## Critères d'acceptation

1. Après une déconnexion sans réseau, la session ne se rouvre jamais seule, même après un rechargement.
2. Dès que le serveur répond, la session est fermée chez lui aussi.
3. La personne suivante se connecte normalement et garde sa propre session.
4. Un serveur qui ne répond pas ne bloque pas l'écran plus de 5 secondes.

## Hors périmètre

- Se connecter sans réseau : le serveur reste seul à vérifier le mot de passe.
