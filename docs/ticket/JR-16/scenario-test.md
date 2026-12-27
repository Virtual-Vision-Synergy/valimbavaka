# Scénario de test — JR-16 · Fichiers de clôture identiques à l'écran

Statut : ✅ tests automatiques verts · Vérifié à la main le 27/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Prestations du jour | 2 prestations, 70 000 Ar, espèces et MVola | « comprises dans les encaissements » | `ClosingFileWriterTest.pdf_servicesOfTheDay_saysTheirMoneyIsCounted` | ✅ | ✅ main |
| 2 | Argent préparé remis en caisse | 15 000 remis, fond 48 000 | décaissé 0, remis 15 000, attendu 63 000 | `ClosingFileWriterTest.files_preparedCashPutBack_showItApartFromTheWithdrawals` | ✅ | ✅ main |
| 3 | Écart de caisse expliqué | -1 000, « monnaie » | l'explication est dans le fichier | `ClosingFileWriterTest.pdf_gapAndPreparation_printsTheExplanationAndWhatBecameOfTheMoney` | ✅ | ✅ main |
| 4 | Décaissement préparé | DEC-0011 effectué, DEC-0008 annulé | numéro, montant, état | même test | ✅ | ✅ main |
| 5 | Reste de la veille | 20 000 | « compris dans le fond du matin » | même test | ✅ | — |
| 6 | Rien à signaler | écart 0, rien de préparé | aucune ligne en plus | `ClosingFileWriterTest.pdf_nothingToSayOfTheTill_addsNoRemark` | ✅ | ✅ main |
| 7 | Écart de stock expliqué | « Casse », « flacon tombé » | motif et explication | `DayClosingExportIT.exportXlsx_closedDay_keepsTheFrozenCountWhateverMovesAfterTheLock` | ✅ | ✅ main |
| 8 | Montant avec centimes | 1 923 961,90 | deux décimales, comme à l'écran | `ClosingFileWriterTest.pdf_earlierSaleCreditedThatDay_printsTheReturnsApartWithTheNet` | ✅ | — |
| 9 | Explication très longue | 300 caractères | entière, sur plusieurs lignes | `PdfExporterTest.export_detailLongerThanThePage_isWrittenWholeOnSeveralLines` | ✅ | ✅ main |
| 10 | Journée ancienne | 21/12, avant les décaissements préparés | 310 420 « Pour le chef », cases vides gardées | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 27/12/2026 : application réelle et PostgreSQL 16, clôtures des 21, 24, 25 et 27/12. Chaque chiffre du
  PDF et de l'Excel est comparé à ce que lit l'écran de clôture.
- Tests automatiques : verts dans la CI de la PR 354, le 27/12/2026.
