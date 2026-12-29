# SYS-20 · Sauvegarde surveillée et mise à jour plus sûre

> Ticket GitHub [#383](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/383) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux être prévenu si les sauvegardes s'arrêtent et qu'une mise à jour ratée ne coupe pas la boutique,
afin de ne jamais perdre une journée.

## Le problème

- Une sauvegarde arrêtée ne se voit que dans les journaux du poste.
- Si Docker refuse de démarrer la nouvelle version, l'ancienne n'est pas remise.
- Les sauvegardes d'avant déploiement ne sont jamais supprimées.
- Après une veille du poste, la sauvegarde attend jusqu'à 30 minutes.

## Critères d'acceptation

1. La cloche de l'administrateur prévient si la dernière sauvegarde a plus de 24 heures, avec sa date.
2. Même alerte pour la copie dans le deuxième dossier, s'il est configuré.
3. L'alerte revient chaque jour, même déjà lue ; une vendeuse ne la voit pas.
4. Un démarrage refusé par Docker remet la version précédente.
5. Un téléchargement raté ne touche à rien.
6. Les 15 dernières sauvegardes d'avant déploiement sont gardées ; aucun autre fichier n'est supprimé.
7. Au réveil du poste, la sauvegarde part en moins d'une minute.

## Choix

- L'application lit seulement la date des fichiers, dans un dossier monté en lecture seule. Elle ne lance, n'ouvre et ne supprime aucune sauvegarde.
- Un dossier illisible compte comme une sauvegarde absente : mieux vaut une alerte de trop.

## Dépend de

- [SYS-07](../SYS-07/description.md), [SYS-11](../SYS-11/description.md)
