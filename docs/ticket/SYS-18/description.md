# SYS-18 · Utiliser l'application au téléphone

> Ticket GitHub [#313](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/313) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.6.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, livreur ou administrateur, je veux lire et toucher chaque écran sur mon téléphone, et voir dans
Ventes & factures le net, les espèces et le MVola chacun à part, afin de travailler sans ordinateur.

## Ce qui n'allait pas

- Montants, statuts et dates coupés dans les tableaux et les filtres ; boutons trop petits pour le doigt.
- L'iPhone zoomait à chaque champ touché.
- Toucher « Voir » sur une vente semblait ne rien faire : la facture s'ouvrait sous la liste.
- À la caisse, le ticket était tout en bas, sous le catalogue.
- Le net du jour était écrit en petit dans le bloc des articles vendus, loin des espèces et du MVola.

## Critères d'acceptation

1. À 360 px et 390 px, aucune page ne défile de côté et aucun montant, statut ou date n'est coupé.
2. Au doigt, un bouton ou un champ mesure au moins 44 px (40 px pour les choix groupés), et son texte 16 px.
3. Ventes & factures montre quatre cases : net du jour, total encaissé, espèces, MVola ; les deux dernières même à zéro.
   Orange Money, carte et les autres s'ajoutent s'ils ont servi.
4. Tant que les espèces sont masquées à une vendeuse, le net, le total et le montant des articles vendus le sont aussi.
5. Sur un écran étroit, « Voir » amène à la vente ; « Retour à la liste » ramène à sa ligne.
6. À la caisse, la barre du bas dit combien d'articles sont au ticket et y amène.
7. Rien ne change sur l'ordinateur de la boutique (1366 px), hors les cases du critère 3.

## Hors périmètre

- Une application à installer depuis un magasin d'applications.

## Dépend de

- [VTE-13](../VTE-13/description.md), [VTE-11](../VTE-11/description.md), [SYS-16](../SYS-16/description.md)
