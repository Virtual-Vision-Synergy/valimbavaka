# JR-14 · Fond de caisse gardé à la clôture

> Ticket GitHub [#340](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/340) · Demandé par And-Matia le 26/12/2026 · Version visée : v1.9.2

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux écrire le fond de caisse que je garde le soir, afin que l'application calcule la somme à
préparer pour le chef.

## Critères d'acceptation

1. La carte Caisse de la clôture a un champ « Fond de caisse gardé », entre 0 et les espèces comptées.
2. « À préparer pour le chef » = espèces comptées − fond gardé. « Préparer un décaissement » montre ce calcul et le
   confirme, sans autre montant à taper.
3. Le champ propose le dernier fond gardé un soir où de l'argent a été mis de côté, jamais plus que le compté.
4. Le fond est obligatoire dès que des espèces sont comptées. Si tout reste dans la caisse, on écrit le montant compté.
5. Le verrouillage attend que le reste soit préparé. L'écran dit quelle caisse et quoi faire.
6. Une fois l'argent préparé, le fond est affiché sans pouvoir être changé : il faut annuler la préparation.

## Exemple

| Ligne | Montant |
|---|---|
| Espèces comptées | 963 420 Ar |
| Fond de caisse gardé (écrit) | 34 000 Ar |
| À préparer pour le chef (calculé) | 929 420 Ar |

Remplace la saisie de la somme préparée de [DEP-04](../DEP-04/description.md) et rend le champ de
[JR-12](../JR-12/description.md).

## Hors périmètre

- Le serveur accepte encore un verrouillage sans préparation : la règle est tenue par l'écran.
