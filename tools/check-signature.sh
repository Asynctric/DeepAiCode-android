# Mad By Jamal • Asynctric
set -euo pipefail
cd "$(dirname "$0")/.."

signature="Mad By Jamal • Asynctric"
files="$(find . -type f \( \
  -name '*.kt' -o -name '*.kts' -o -name '*.xml' -o -name '*.md' -o \
  -name '*.yml' -o -name '*.yaml' -o -name '*.sh' -o -name '*.mjs' -o \
  -name '*.js' -o -name '*.properties' -o -name 'LICENSE' -o -name '.gitignore' \
  \) -not -path './.git/*' -not -path './.gradle/*' -not -path './build/*' \
  -not -path './app/build/*' -not -path './app/src/main/assets/runtime/*' \
  -not -path './.cache/*' -not -path './tmp/*' | sort)"

fail=0
count=0
for file in $files; do
  count=$((count + 1))
  first="$(head -n 1 "$file")"
  last="$(tail -n 1 "$file")"
  case "$first" in
    "// $signature"|"<!-- $signature -->"|"# $signature") ;;
    *) echo "missing first signature: $file" >&2; fail=1 ;;
  esac
  case "$last" in
    "// $signature"|"<!-- $signature -->"|"# $signature") ;;
    *) echo "missing last signature: $file" >&2; fail=1 ;;
  esac
done

if [ "$fail" -ne 0 ]; then
  exit 1
fi
printf 'source signatures ok: %s files\n' "$count"
# Mad By Jamal • Asynctric
