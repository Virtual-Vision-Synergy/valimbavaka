# Scénario de test — SYS-18 · Utiliser l'application au téléphone

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Administrateur, vendeuse et livreur ; journée ouverte avec des ventes en espèces et en MVola, un article en rupture.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application.

## Cases de Ventes & factures

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Net avec dépenses | ventes 42 500, dépenses 12 500 | 30 000 Ar | `day-payments.spec.ts` « donne le net du jour, dépenses retirées », `sales-page.spec.ts` « retire les dépenses internes… » | ☐ | ✅ main |
| 1b | Retour d'un autre jour | 24 000 rendus | net 6 000 Ar | `sales-page.spec.ts` « montre à part ce qui est revenu… » | ☐ | — |
| 1c | Une seule vendeuse choisie | Miora | dépenses non retirées | `sales-page.spec.ts` « ne retire pas les dépenses… » | ☐ | — |
| 1d | Jour sans vente | aucune | espèces et MVola à 0 Ar | `day-payments.spec.ts` « montre toujours espèces et MVola… » | ☐ | — |
| 1e | Vendeuse, journée ouverte | — | net et total « Masqué » | `day-payments.spec.ts` « masque aussi le net… », « dit pourquoi les espèces sont masquées… » | ☐ | ✅ main |

## Au téléphone

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Toutes les pages | 360 px et 390 px, trois rôles | aucun défilement de côté | — (à la main) | — | ✅ main |
| 2b | Gestes | menu, recherche, notifications, fenêtres, détails | rien de coupé | — (à la main) | — | ✅ main |
| 3 | « Voir » puis retour | VTE-0011 | la vente, puis sa ligne dans la liste | `sales-page.spec.ts` « ramène à la vente quittée… » | ☐ | ✅ main |
| 4 | Ticket de la caisse | 2 savons | « Voir le ticket (2 articles) » | `pos-ticket.spec.ts` « rappelle dans la barre du bas… » | ☐ | ✅ main |
| 4b | Ticket vide | — | pas de lien | idem | ☐ | — |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Vendre depuis un vrai téléphone | étapes lisibles, pas de zoom sur les champs | 🧪 |
| R2 | Ouvrir une vente puis revenir | on retrouve la ligne quittée | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle, Chromium réglé comme un téléphone. **Pas encore vu sur un vrai téléphone.**
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
