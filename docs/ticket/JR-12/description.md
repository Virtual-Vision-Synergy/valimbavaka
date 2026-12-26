# JR-12 · Fond de caisse gardé et reste à remettre au chef

> Ticket GitHub [#330](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/330) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.8.1

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

> Depuis [DEP-04](../DEP-04/description.md), le fond gardé ne se saisit plus : c'est le compté moins l'argent préparé.
> Depuis [JR-14](../JR-14/description.md), il se saisit de nouveau et l'argent à préparer se calcule.

## User story

En tant que vendeuse, je veux écrire le soir combien reste dans la caisse pour demain, afin que le reste, à remettre au
chef, soit connu et que tous les montants de la clôture soient justes, décaissement compris.

## Critères d'acceptation

1. La clôture a un champ « Fond de caisse gardé », entre 0 et les espèces comptées ; vide, tout reste dans la caisse.
2. « À remettre au chef » = espèces comptées − fond gardé.
3. Le calcul est affiché en entier : fond du matin + encaissé en espèces − dépenses − décaissements = espèces attendues.
4. Un décaissement saisi après le comptage baisse l'attendu, le compté et le reste à remettre du même montant ; l'écart
   ne change pas et on ne recompte pas. Une vente ou une dépense après le comptage demande toujours de recompter.
5. Le montant à remettre est proposé dans le formulaire de décaissement.
6. Une clôture verrouillée sans décaissement laisse le reste dans la caisse du lendemain, sur la ligne « Pas encore remis
   hier », jusqu'au décaissement.
7. Le fond gardé, le reste à remettre et l'encaissé en espèces sont dans l'Excel et le PDF.

## Remplace

- DEP-02 : « tout ce qui est compté reste dans la caisse » n'est plus vrai que si le champ est vide.
