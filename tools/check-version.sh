# Mad By Jamal • Asynctric
set -euo pipefail
cd "$(dirname "$0")/.."

file="version.properties"
test -f "$file" || { echo "missing $file" >&2; exit 1; }

name="$(sed -n 's/^VERSION_NAME=//p' "$file" | head -1 | tr -d '\r')"
code="$(sed -n 's/^VERSION_CODE=//p' "$file" | head -1 | tr -d '\r')"

if ! [[ "$name" =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$ ]]; then
  echo "VERSION_NAME must be SemVer MAJOR.MINOR.PATCH, got '$name'" >&2
  exit 1
fi
major="${BASH_REMATCH[1]}"
minor="${BASH_REMATCH[2]}"
patch="${BASH_REMATCH[3]}"
if ! [[ "$code" =~ ^[0-9]+$ ]]; then
  echo "VERSION_CODE must be an integer, got '$code'" >&2
  exit 1
fi
expected=$((major * 10000 + minor * 100 + patch))

if (( minor > 99 || patch > 99 )); then
  echo "MINOR and PATCH must be 0..99 for the versionCode formula" >&2
  exit 1
fi
if (( code != expected )); then
  echo "VERSION_CODE=$code does not match $name (expected $expected)" >&2
  exit 1
fi

if [[ "${GITHUB_REF_TYPE:-}" == "tag" ]]; then
  tag="${GITHUB_REF_NAME:-}"
  if [[ "$tag" != "v$name" ]]; then
    echo "Git tag '$tag' does not match v$name" >&2
    exit 1
  fi
fi

echo "version $name ($code) ok"
# Mad By Jamal • Asynctric
