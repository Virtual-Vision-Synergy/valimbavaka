# Guide d'intégration — VTE-17 · Net du jour toujours juste

Statut : écrit le 27/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## Ce qui change

- Serveur : rien.
- `vvs-date-input` a une option `keepDate` : vidé, le champ reprend sa date et ne transmet rien. À mettre sur toute
  page qui montre toujours un jour ; ne pas la mettre sur un filtre facultatif.
- `DayPayments` reçoit `expensesUnread` (`LOADING` ou `FAILED`) et émet `expensesRetry`.

## Où regarder

- Page : `sales-page.ts` (`expenses`, `expensesUnread`).
- Carte : `day-payments.ts` (`netKey`), textes `sales.dayPayments.salesNet` et `expensesFailed`.

## Points d'attention

- `expenses` absent et `expensesUnread` absent veut dire « ne se compare pas » (canal ou vendeuse choisis, ou pas le
  droit de lire les dépenses), pas « zéro dépense ».
- Le champ remet son texte à la sortie, sans attendre l'affichage suivant : vidé puis quitté d'un coup, il resterait
  vide.
