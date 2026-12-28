# ART-10 · Import d'articles sans perte de données

> Ticket GitHub [#366](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/366) · Demandé par And-Matia le 28/12/2026 · Correctif de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux qu'un import d'articles ne change que ce que mon fichier dit, afin de ne pas perdre
un coût ou un fournisseur sans le savoir.

## Le problème

Avec « Écraser », un fichier sans colonne « coût » vide le coût de chaque article, sans avertissement. Une ligne
signalée comme doublon s'applique quand même au clic suivant. Un article au kilo avec 2,5 en stock peut passer à la
pièce, ce que la fiche refuse.

## Critères d'acceptation

1. Avec « Écraser », une colonne absente du fichier garde la valeur de l'article ; une case vide l'efface.
2. Un code ou un code-barres répété dans le fichier n'est jamais appliqué, même avec « Écraser » : la ligne est à
   corriger dans le fichier.
3. Un article dont le stock n'est pas entier ne passe pas « à la pièce » par l'import, avec le même message que la
   fiche.

## Hors périmètre

- Les colonnes obligatoires (nom, type, unité, seuil) le restent.
- Deux lignes qui visent le même article, l'une par son code et l'autre par son code-barres, ne sont pas reconnues comme
  doublon.
