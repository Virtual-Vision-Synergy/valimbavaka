# Guide d'intégration — VTE-18 · Ventes faites sans réseau au bon prix

Statut : écrit le 28/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## Ce qui change

- `POST /api/v1/sales` lit l'en-tête `X-Entered-At`, déjà envoyé par la file du poste au rejeu seulement (SYS-17).
- Champ facultatif `displayedTotal` : le net affiché à la caisse. Il ne fixe jamais un prix ; une vente gardée par une
  ancienne version, sans ce champ, passe comme avant.
- Aucune migration.

## Où regarder

- Vente rejouée : `SaleReplay`, porté par `SaleCommand` ; `null` pour une vente faite en direct.
- Promotions d'un moment passé : `PromotionService.priceBasketAt`, `Promotion.statusAt`,
  `PromotionRepository.findAutomaticActiveAt`.
- Trace de l'écart : `SaleLedger.traceDifference` (journal, ressource `SALE`, action `UPDATE`).
- Poste : `amountGap` (`outbox-entry.ts`), `OutboxService.lastGap`, message `sync.amountGapToast` dans `sync-status.ts`.

## Points d'attention

- Un poste dont l'horloge est en avance est traité comme une vente de maintenant.
- Une saisie d'un autre jour demande toujours l'accord de la personne (SYS-17) ; une fois acceptée, elle compte sur la
  journée d'aujourd'hui, avec les promotions du jour de la saisie.
- L'heure vient du poste : le journal garde l'heure de saisie des ventes comptées un autre jour.
- Un écart de moins de 1 Ar est un arrondi : il n'est ni annoncé ni tracé.
