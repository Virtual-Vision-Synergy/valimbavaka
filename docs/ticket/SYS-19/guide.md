# Guide d'intégration — SYS-19 · Contrôle des PR rouge à tort

Statut : écrit le 28/12/2026 · [description](description.md) · [scénario](scenario-test.md)

- Règle : `.github/scripts/check_conventions.py` (`PLATFORM_FOOTER`), lancée par `.github/workflows/conventions.yml`,
  qui ne change pas.
- Si la plateforme change son pied, le contrôle redevient rouge : c'est cette ligne qu'il faut adapter.
- Une PR ouverte avant ce correctif reste rouge tant qu'elle n'a pas reçu `develop`.
