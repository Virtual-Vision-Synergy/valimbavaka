# Scénario de test — VTE-11 · Caisse en 3 étapes

Statut : tests automatiques écrits, ☐ à lancer en CI · Passé à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée du jour ouverte avec du stock en boutique ; une vendeuse et un administrateur.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application.

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Quantité tapée | 1 savon, on tape 6 | 6 savons, net 51 000 | `pos-ticket.spec.ts` « remplace la quantité de la ligne en une saisie » | ☐ | ✅ main |
| 1b | Au-delà du stock | 25 tapé, stock 10 | 10, message « il n'en reste que 10 » | `pos-ticket.spec.ts` « se limite au stock et le dit » | ☐ | ✅ main |
| 1c | Vide, 0, lettres | « », « 0 », « abc » | quantité inchangée | `pos-ticket.spec.ts` « garde la quantité quand la saisie est… » | ☐ | — |
| 1d | Retirer une ligne | 3 savons, corbeille | ticket vide | `pos-ticket.spec.ts` « retire une ligne en un geste… » | ☐ | ✅ main |
| 1e | Vider | « Vider » puis confirmer | rien avant la confirmation | `pos-ticket.spec.ts` « vide le ticket seulement après confirmation » | ☐ | — |
| 1f | Sans vendeuse | administrateur, 1 savon | « Passer au paiement » bloqué, raison affichée | `pos-ticket.spec.ts` « demande la vendeuse avant de passer au paiement » | ☐ | ✅ main |
| 2 | Billets proposés | net 45 000 | 50 000, 60 000, 100 000 | `cash-suggestions.spec.ts`, `pos-payment.spec.ts` « propose les billets probables… » | ☐ | ✅ main |
| 2b | Monnaie | net 65 000, reçu 80 000 | 15 000 à rendre | `pos-payment.spec.ts` « affiche la monnaie à rendre… » | ☐ | ✅ main |
| 2c | MVola | mode MVola | pas de montant reçu, rappel de vérifier | `pos-payment.spec.ts` « hors espèces, ne demande pas de montant reçu… » | ☐ | ✅ main |
| 2d | Paiement partagé | 3 000 MVola sur 8 500 | reste 5 500 en espèces | `pos-payment.spec.ts` « partage le paiement… » | ☐ | ✅ main |
| 2e | Tout offert | 1 savon offert | « rien à payer », encaissement possible | `pos-payment.spec.ts` « un ticket entièrement offert… » | ☐ | ✅ main |
| 3 | Vente terminée | 65 000, reçu 70 000 | 5 000 à rendre en grand, reçu, « Nouvelle vente » | `pos-done.spec.ts` « montre la monnaie à rendre… », `pos-page.spec.ts` « montre la vente terminée… » | ☐ | ✅ main |
| 3b | Prix changé pendant la vente | 22 000 affiché, 23 000 enregistré | averti, « il manque encore 1 000 Ar » | `finished-sale.spec.ts` « recalcule la monnaie… », `pos-done.spec.ts` « avertit quand le prix a changé… » | ☐ | ✅ main |
| 3c | Hors ligne | réseau coupé | « Vente gardée sur ce poste », puis envoyée au retour | `pos-page.spec.ts` « ne propose aucun reçu pour une vente mise en file… » | ☐ | ✅ main |
| 4 | Retour en arrière | carte choisie, puis Échap | lignes et mode gardés | `pos-page.spec.ts` « Modifier les articles garde… », « Échap revient aux articles… » | ☐ | ✅ main |
| 5 | Stock pris par une collègue | 6 demandés, 3 restants | refus affiché, article nommé, ticket gardé, second essai accepté | `pos-page.spec.ts` « un refus du serveur reste affiché… », `pos-payment.spec.ts` « dit quel article manque… » | ☐ | ✅ main |
| 6 | F12 maintenu | touche enfoncée | une seule étape | `pos-page.spec.ts` « F12 maintenu enfoncé… » | ☐ | ✅ main |
| 6b | Double clic sur « Encaisser » | 1 baume, MVola | une seule vente | `pos-page-hold.spec.ts` « pendant l'envoi, ni retour… » | ☐ | ✅ main |
| 6c | F8 au paiement, puis reprise | 1 baume, MVola | revient aux articles, MVola gardé | `pos-page-hold.spec.ts` « F8 pendant le paiement… » | ☐ | ✅ main |
| 7 | Tailles d'écran | 1366 × 657 et 390 × 664 | aucun défilement horizontal, bouton principal visible | — (à l'écran) | — | ✅ main |

## Résultat de l'exécution

- À la main : ventes complètes sur PC et téléphone (navigateur réel, base jetable) : stock, prix changé, coupure de
  réseau, mise en attente, double clic (une seule vente en base).
- Automatique : à lancer par la CI.
- 🧪 Recette : une vendeuse fait trois ventes réelles sans aide.
