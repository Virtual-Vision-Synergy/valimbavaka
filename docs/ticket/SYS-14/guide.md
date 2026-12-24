# Guide d'intégration — SYS-14 · Dates au format JJ/MM/AAAA partout

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Saisir une date

- Utiliser `vvs-date-input` (`valimbavaka-ui/src/app/shared/components/date-input/date-input.ts`), jamais
  `type="date"` : le champ natif suit la langue du navigateur.
- Filtre : `[value]` et `(valueChange)`. Formulaire : `formControlName`, avec `Validators.required`.
- Date et heure : attribut `withTime`. Lier le libellé avec `inputId`, l'erreur avec `describedBy` et `invalid`.
- La valeur échangée est ISO (`AAAA-MM-JJ`). Exemple de filtre : `expenses-page.html` ; de formulaire :
  `promotion-form.html`.

## Afficher une date

- Dans un gabarit : le pipe `shortDate`.
- En TypeScript : `formatDay`, `formatWeekday`, `formatInstant` (`shared/utils/format-date.ts`).

## Points d'attention

- `min` et `max` ne bornent que le calendrier. Le formulaire et le serveur contrôlent toujours la valeur.
- Une date impossible vide la valeur du formulaire ; un filtre garde la dernière date valable.
- Dans un test, taper `24/12/2026` puis envoyer l'événement `input`, et `blur` pour une date courte.
