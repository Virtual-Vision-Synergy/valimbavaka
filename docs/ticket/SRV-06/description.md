# SRV-06 · Sauvegardes gardées dans le temps et ouverture plus rapide

> Ticket GitHub [#304](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/304) · Demandé par And-Matia le 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que les données de la boutique soient sauvegardées dans la durée et que l'ouverture
de la journée soit rapide, afin de ne rien perdre et de ne pas attendre le matin.

## Critères d'acceptation

1. Le staging (données réelles de la boutique) et la prod sont sauvegardés toutes les 30 minutes : 48 dernières copies,
   une par jour pendant 30 jours, une par mois pendant 12 mois.
2. Une sauvegarde illisible n'est jamais gardée et n'entraîne aucune suppression ; aucun fichier étranger n'est supprimé.
3. Le conteneur de sauvegarde passe « unhealthy » si la dernière copie a plus de 2 heures.
4. Un deuxième dossier, facultatif, reçoit les copies du jour et du mois.
5. La marche à suivre pour que l'application redémarre avec le poste Windows est documentée.
6. Les journaux des conteneurs ne remplissent plus le disque.
7. L'ouverture de la journée et les mouvements groupés lisent les articles, emplacements, soldes et l'auteur une fois.
8. Une ouverture vers plusieurs destinations pendant des transferts ne se bloque plus.
9. La cloche lit un état de journée léger ; la liste des livraisons et la clôture font moins de lectures.

## Choix

- « 48 dernières copies » et non « moins de 24 h » : un poste éteint la nuit garde toujours ses dernières copies.
- Le staging est aussi sauvegardé avant chaque déploiement, comme la prod.

## Hors périmètre

- Chiffrer les fichiers de sauvegarde ; regrouper les insertions SQL ; baisser le niveau des journaux du staging.

## Dépend de

- [STK-02](../STK-02/description.md), [TRF-01](../TRF-01/description.md), [JR-01](../JR-01/description.md),
  [JNL-01](../JNL-01/description.md), [STK-04](../STK-04/description.md)
