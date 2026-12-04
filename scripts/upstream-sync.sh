#!/usr/bin/env bash
# Porta in DumbTube le modifiche fatte su SmartTube (e sui suoi moduli) dopo il commit base in UPSTREAM.txt.
# Applica le patch con merge a tre vie: i file in conflitto restano con i marcatori <<<<<<< da risolvere.
# Uso: scripts/upstream-sync.sh   (dalla radice del repo, con l'albero di lavoro pulito)
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

if [ -n "$(git status --porcelain)" ]; then
  echo "Albero di lavoro non pulito: fai commit o stash prima." >&2
  exit 1
fi

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
summary=""
conflicts=0
new_upstream=$(mktemp)

while read -r path repo base; do
  [[ -z "$path" || "$path" == \#* ]] && { echo "$path $repo $base" | sed 's/  */ /g' >> "$new_upstream"; continue; }

  url="https://github.com/$repo.git"
  dir="$tmp/$(basename "$repo")"
  git clone --quiet --filter=blob:none --no-checkout "$url" "$dir"
  head=$(git -C "$dir" rev-parse HEAD)

  if [ "$head" = "$base" ]; then
    summary+="$repo: nessuna novità\n"
    printf '%-17s %-27s %s\n' "$path" "$repo" "$base" >> "$new_upstream"
    continue
  fi

  count=$(git -C "$dir" rev-list --count "$base..$head")
  summary+="$repo: $count commit nuovi\n"
  git -C "$dir" log --oneline "$base..$head" | sed 's/^/    /' > "$tmp/$(basename "$repo").log"

  # Oggetti dell'upstream nel nostro repo, servono al merge a tre vie
  git fetch --quiet --no-tags "$dir" "$head"

  # Patch senza i puntatori dei submodule (i moduli sono copiati nel repo)
  git -C "$dir" diff --binary --ignore-submodules=all "$base" "$head" -- . ':(exclude).gitmodules' > "$tmp/patch.diff"

  dir_opt=()
  [ "$path" != "." ] && dir_opt=(--directory="$path")

  if git apply --3way --whitespace=nowarn "${dir_opt[@]}" "$tmp/patch.diff"; then
    summary+="    applicato senza conflitti\n"
  else
    conflicts=1
    summary+="    CONFLITTI: controlla i file con <<<<<<<\n"
  fi
  printf '%-17s %-27s %s\n' "$path" "$repo" "$head" >> "$new_upstream"
done < UPSTREAM.txt

cp "$new_upstream" UPSTREAM.txt

echo -e "\n== Riepilogo ==\n$summary"
cat "$tmp"/*.log 2>/dev/null || true
[ $conflicts -eq 0 ] || { echo "Ci sono conflitti da risolvere prima del commit."; exit 2; }
