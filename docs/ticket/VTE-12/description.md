# VTE-12 · Avoirs du jour comptés partout et vente jamais doublée

> Ticket GitHub [#295](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/295) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.6.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que les articles rendus et l'argent remboursé soient comptés le même jour sur tous
les écrans, et qu'une vente renvoyée ne soit jamais enregistrée deux fois, afin de pouvoir me fier aux chiffres du soir.

## Ce qui n'allait pas

- Une vente du 28 remboursée le 29 baissait le chiffre d'affaires du 29 au tableau de bord, au livre des ventes et dans
  la caisse de clôture, mais ni la page Ventes ni les « Articles vendus » de la clôture ne le montraient.
- Une vente renvoyée par un poste resté éteint plus de 24 h était enregistrée une seconde fois.
- Les PDF arrondissaient les quantités à 2 décimales ; le total d'articles de la clôture était écrit avec un point.
- Un montant plus grand que la colonne de la base donnait une erreur 500.

## Critères d'acceptation

1. La page Ventes et la clôture (PDF, Excel) montrent à part les articles rendus ce jour-là, vendus un autre jour, et
   leur net est celui du tableau de bord, du livre des ventes et de la caisse de clôture.
2. Une vente renvoyée avec la même clé rend la première vente, quel que soit le délai et même si la journée a changé.
3. Les autres écritures mises en file hors ligne sont protégées bien au-delà de 24 h.
4. Les quantités gardent leurs 3 décimales dans les PDF, avec la virgule française.
5. Un montant de vente trop grand est refusé par un message (422) et n'enregistre rien.

## Hors périmètre

- Le mois auquel l'annulation d'une commission est rattachée.
- Les avoirs sur une partie seulement de la vente.

## Dépend de

- [VTE-07](../VTE-07/description.md), [FAC-04](../FAC-04/description.md), [SYS-02](../SYS-02/description.md),
  [JR-06](../JR-06/description.md)
