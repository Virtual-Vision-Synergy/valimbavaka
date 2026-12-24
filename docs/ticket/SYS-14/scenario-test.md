# Scénario de test — SYS-14 · Dates au format JJ/MM/AAAA partout

Statut : tests automatiques à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Un administrateur ; un navigateur en anglais (États-Unis).
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Saisie

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Lecture | 23 décembre 2026 | « 23/12/2026 » | `date-input.spec.ts` « affiche la date en JJ/MM/AAAA » | ☐ | ✅ main |
| 1b | Frappe sans barres | `24122026` | « 24/12/2026 », liste relue une seule fois | `date-input.spec.ts` « pose les barres pendant la frappe et prend la date dès qu’elle est complète » | ☐ | ✅ main |
| 1c | Date courte | `1/2/2027` puis Tab | « 01/02/2027 » | `date-input.spec.ts` « complète une date courte en quittant le champ » | ☐ | ✅ main |
| 1d | Calendrier | clic sur l'icône | la date choisie s'affiche en JJ/MM/AAAA | `date-input.spec.ts` « reprend la date choisie dans le calendrier du navigateur » | ☐ | ☐ |
| 1e | Champ vidé, champ traversé | effacer puis Tab ; Tab seul | valeur vide ; rien | `date-input.spec.ts` « transmet une valeur vide quand le champ est vidé, et rien quand on le traverse » | ☐ | ☐ |
| 1f | Date et heure | `251220260930` (retour de shooting) | « 25/12/2026 09:30 » | `typed-date.spec.ts` | ☐ | ✅ main |

## Dates refusées

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 3 | Jour inexistant | 31/02/2026, 29/02/2026 | message sous le champ, rien d'envoyé | `date-input.spec.ts` « garde une date impossible à l’écran, explique le format et ne transmet rien » | ☐ | ✅ main |
| 3b | Mois et jour inversés | 12/24/2026 | refusée | `typed-date.spec.ts` | ☐ | ☐ |
| 3c | Formulaire | 31/02/2026 puis 23/12/2026 | invalide, puis valide | `date-input.spec.ts` « rend un formulaire invalide tant que la date est impossible, puis valide » | ☐ | ☐ |
| 3d | Heure limite | 24:00 | refusée | `typed-date.spec.ts` « lit la date avec son heure, et refuse 24:00 » | ☐ | ☐ |

## Affichage

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Date seule, avec jour | 2026-11-10 | « 10/11/2026 », « mardi 10/11/2026 » | `format-date.spec.ts` | ☐ | ✅ main |
| 2b | Passage de minuit | 30/11/2026 21:30 UTC | « 01/12/2026 00:30 » | `format-date.spec.ts` « écrit un instant à l'heure de Madagascar, déjà le lendemain à 21:30 UTC » | ☐ | — |
| 2c | Tournée des écrans | 25 pages, navigateur en anglais | aucune autre écriture de date | — (à la main) | — | ✅ main |
| 2d | Téléphone | 390 px, 8 pages | aucun débordement | — (à la main) | — | ✅ main |

## Sécurité et erreurs

- Aucune route ni aucun droit modifié. Les contrôles du serveur sur les dates restent en place.

## Résultat de l'exécution

- À la main le 24/12/2026, sur une base de démonstration : cas ✅ main ci-dessus.
- Tests automatiques : à lancer en CI.
