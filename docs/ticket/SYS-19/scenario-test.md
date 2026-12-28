# Scénario de test — SYS-19 · Contrôle des PR rouge à tort

Statut : ✅ vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

| # | Cas | Résultat attendu | Main |
|---|---|---|---|
| 1 | Corps réel de la PR 361, avec le pied | accepté | ✅ |
| 2 | Même pied, fins de ligne Windows | accepté | ✅ |
| 3 | Corps sans pied | accepté | ✅ |
| 4 | Mention dans le corps, plus le pied | bloqué | ✅ |
| 5 | Pied placé au milieu du corps | bloqué | ✅ |
| 6 | Pied répété deux fois | bloqué | ✅ |
| 7 | Autre formule d'attribution | bloqué | ✅ |
| 8 | Mention dans le titre | bloqué | ✅ |

Fonction `check_pull_request` appelée avec chaque texte.
