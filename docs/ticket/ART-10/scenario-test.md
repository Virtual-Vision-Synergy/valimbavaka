# Scénario de test — ART-10 · Import d'articles sans perte de données

Statut : tests automatiques passés en CI le 28/12/2026 · Vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Colonnes absentes, « Écraser » | fichier sans coût, prix, gamme, code-barres ni fournisseur | seuil changé, le reste gardé | `ArticleImportRowProcessorTest.process_columnsMissingFromTheFile_keepTheValuesOfTheArticle`, `ArticleImportIT.importArticles_missingColumnsAndRepeatedRow_keepTheCostAndTheFirstRow` | ✅ | ✅ main |
| 2 | Case vide dans une colonne présente | colonne `cost`, case vide | coût effacé, prix gardé | `ArticleImportRowProcessorTest.process_emptyCellOfAColumnInTheFile_erasesTheValue` | ✅ | — |
| 3 | Doublon au premier envoi | même code lignes 1 et 2 | ligne 1 en conflit, ligne 2 invalide | `ArticleImportServiceImplTest.importArticles_codeRepeatedInFile_rejectsSecondRow`, `ArticleImportServiceImplTest.importArticles_barcodeRepeatedInFile_rejectsSecondRowWithoutProcessingIt` | ✅ | ✅ main |
| 4 | Doublon rejoué seul | ligne 2 seule, « Écraser » | toujours refusée, la ligne 1 gagne | `ArticleImportServiceImplTest.importArticles_repeatedRowReplayedInOverwriteMode_isStillRejected`, `ArticleImportIT.importArticles_missingColumnsAndRepeatedRow_keepTheCostAndTheFirstRow` | ✅ | — |
| 5 | Passage à la pièce, stock non entier | beurre de karité, 15,5 kg | ligne invalide, unité gardée, rien au journal | `ArticleImportRowProcessorTest.process_toPieceWithAFractionInStock_returnsInvalidAndKeepsTheUnit` | ✅ | ✅ main |
| 6 | Passage à la pièce, stock entier | 15 kg | unité changée | `ArticleServiceImplTest.updateArticle_toPieceWithAWholeStock_changesTheUnit` | ✅ | ✅ main |
| 7 | Même règle sur la fiche | — | 422, comme avant | `ArticleServiceImplTest.updateArticle_toPieceWithAFractionInStock_throwsBusinessExceptionAndKeepsTheUnit` | ✅ | — |
| 8 | Droits | sans jeton, vendeuse, livreur | 401, 403, 403 | `ArticleImportSecurityIT` | ✅ | — |
| 9 | Téléphone | 390 px, liste après l'import | rien ne dépasse | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 28/12/2026 : application réelle et PostgreSQL 16, administrateur, bouton « Importer » puis « Écraser »,
  1 366 px et 390 px.
- Tests automatiques : passés en CI le 28/12/2026 (PR #367).
