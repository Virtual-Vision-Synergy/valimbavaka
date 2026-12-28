# Guide d'intégration — ART-10 · Import d'articles sans perte de données

Statut : écrit le 28/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## Ce qui change

- `POST /api/v1/articles/import` : même route, mêmes champs dans le rapport. Aucune migration.
- Colonnes facultatives concernées : `barcode`, `rangeId`, `cost`, `price`, `supplierId`.
- Un doublon du fichier a le statut `INVALID` au lieu de `CONFLICT` : l'écran ne propose donc plus de l'écraser.
- Le texte sous le compte rendu dit la différence entre une case vide et une colonne absente.

## Où regarder

- Colonne absente : `ArticleCsvRecord.has`, `ArticleImportRowProcessor.toDto`.
- Doublons : `ArticleImportServiceImpl.importArticles`.
- Stock entier : `ArticleUnitRule`, partagée par la fiche (`ArticleServiceImpl`) et l'import.

## Points d'attention

- Les doublons se cherchent dans tout le fichier, même quand `onlyRows` ne demande que certaines lignes : la première
  gagne toujours.
- Une nouvelle règle de la fiche qui dépend de l'article existant doit aussi être appelée par
  `ArticleImportRowProcessor.replace`.
