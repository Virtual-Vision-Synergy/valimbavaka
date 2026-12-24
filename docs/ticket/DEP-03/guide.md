# Guide d'intégration — DEP-03 · Décaissement réservé à l'administrateur

[description](description.md) · [scénario](scenario-test.md)

- Migration `2026_12_24-96-changelog.sql` : retire `withdrawals.read` et `withdrawals.create` au rôle `SELLER`. Aucune donnée
  de décaissement n'est touchée. Les routes sont celles de [DEP-02](../DEP-02/guide.md).
- Écran : le menu, la route et le bouton de clôture lisent déjà ces permissions ; `closing-cash-card` choisit la phrase du
  comptage selon `canWithdraw`.

## Points d'attention

- Si le chef prend de l'argent sans administrateur présent, la caisse manque au comptage du soir. Il faut un compte
  administrateur sur place, ou saisir le décaissement à distance avant le verrouillage.
- Un décaissement saisi hors ligne par une vendeuse avant la mise à jour, et pas encore envoyé, sera refusé (403).
