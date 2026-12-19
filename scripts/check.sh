#!/bin/bash
# Vérifications à passer avant un push : utilisé par les sessions d'agent (hook Stop en
# session cloud) et à lancer à la main. Depuis un clone neuf, sur Ubuntu/WSL ou en cloud.
# La CI (.github/workflows/ci.yml) reste la référence et lance les mêmes contrôles.
cd "$(dirname "$0")/.." || exit 1
# Node du poste (nvm) plutôt qu'un npm Windows trouvé par l'interop WSL
[ -s "$HOME/.nvm/nvm.sh" ] && . "$HOME/.nvm/nvm.sh" >/dev/null
failed=()

# Backend : unitaires + Testcontainers + Cucumber + seuil JaCoCo (Docker requis)
if command -v docker >/dev/null && docker info >/dev/null 2>&1; then
  ./mvnw -B -q verify || failed+=("backend: ./mvnw verify")
else
  echo "Docker indisponible : ./mvnw verify a besoin de Docker (Testcontainers)." >&2
  failed+=("backend: Docker indisponible")
fi

# Frontend : build, puis tests Karma s'il y a un Chrome (sinon laissés à la CI)
(
  cd frontend || exit 1
  [ -d node_modules ] || npm ci --no-audit --no-fund >/dev/null || exit 1
  npm run build --silent || exit 1
  chrome="${CHROME_BIN:-$(command -v google-chrome || command -v chromium || command -v chromium-browser)}"
  if [ -n "$chrome" ]; then
    CHROME_BIN="$chrome" npm test --silent -- --watch=false --browsers=ChromeHeadless || exit 1
  else
    echo "Pas de Chrome : tests Karma du front laissés à la CI." >&2
  fi
) || failed+=("frontend: build ou tests")

if [ ${#failed[@]} -gt 0 ]; then
  echo "Échecs :" >&2; printf ' - %s\n' "${failed[@]}" >&2
  exit 1
fi
echo "Toutes les vérifications passent."
