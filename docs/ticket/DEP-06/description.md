# DEP-06 · Décaissement et clôture : écran à jour, lisible au téléphone

> Ticket GitHub [#379](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/379) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux voir ce que ma collègue vient de préparer et compter sur mon téléphone sans défiler,
afin de clôturer vite et sans doublon.

## Le problème

- Deux personnes préparent en même temps : la deuxième est refusée, mais son écran dit encore que rien n'est préparé.
- La liste des décaissements ne dit pas quand le chef a reçu l'argent.
- Au téléphone, les décaissements s'affichent sur des colonnes de deux mots.
- Au téléphone, un article à la clôture prend 240 pixels de haut.

## Critères d'acceptation

1. Après un refus, la caisse est relue : la préparation de la collègue s'affiche et le message reste visible.
2. Même chose après un décaissement direct refusé ou une annulation refusée.
3. Un décaissement confirmé affiche « Reçu le JJ/MM/AAAA HH:MM · confirmé par … », à l'heure de Madagascar.
4. Au téléphone, un décaissement est une fiche : numéro et montant en tête, boutons côte à côte.
5. Au téléphone, théorique, compté et écart restent côte à côte ; un article sans mouvement tient sur deux lignes.

## Choix

- Le montant déjà tapé n'est pas effacé par la relecture.
- Rien n'est retiré à la clôture : le théorique et le compté pré-rempli restent, comme demandé le 22/12/2026.

## Dépend de

- [DEP-04](../DEP-04/description.md), [JR-14](../JR-14/description.md)
