# Guide d'intégration — JR-16 · Fichiers de clôture identiques à l'écran

Statut : écrit le 27/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## API

- `GET /api/v1/days/closing/export` et `/export/pdf` : mêmes routes, contenu corrigé. Aucune migration.
- Feuille « Caisse » : colonne « Remis en caisse » ajoutée après « Décaissé » ; « À remettre » devient « Pour le chef »,
  « Mobile money et carte » devient « MVola, Orange et carte ».

## Où regarder

- `ClosingFileWriter` : `remarks` pour les lignes propres à une caisse, `handedOver` pour le décaissé.
- `ClosingExportReader.reasonOf` : motif et explication d'un écart de stock.
- `PdfTableWriter.writeDetails` : une information trop longue passe à la ligne, dans tous les PDF.

## Points d'attention

- `ClosingCashLineRDto.withdrawals` est déjà diminué de `returned` : ajouter `returned` avant de l'afficher.
- L'état d'un décaissement préparé est celui du moment de l'export : le fichier change si le chef confirme ensuite.
- Un fichier déjà téléchargé garde l'ancienne présentation : l'exporter de nouveau.
