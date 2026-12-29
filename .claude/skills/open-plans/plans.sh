#!/bin/bash
set -euo pipefail

repo=$(git -C "$(dirname "$0")" rev-parse --show-toplevel)
show_all=
all_clones=
for arg in "$@"; do
  case "$arg" in
    --all) show_all=1 ;;
    --clones) all_clones=1 ;;
    *) echo "usage: $(basename "$0") [--all] [--clones]" >&2; exit 2 ;;
  esac
done

clones() {
  local dir
  if [ -z "$all_clones" ]; then
    echo "$repo"
    return
  fi
  for dir in "$(dirname "$repo")"/*/; do
    [ -d "$dir.git" ] && [ "$(git -C "$dir" remote get-url origin 2> /dev/null)" = "$(git -C "$repo" remote get-url origin)" ] \
      && echo "${dir%/}"
  done
  return 0
}

header_of() {
  grep -m 1 '^> Trạng thái:' || true
}

status_in() {
  sed -E 's/^> Trạng thái: *([A-Za-z]+).*/\1/' <<< "$1"
}

updated_in() {
  sed -nE 's/.*Cập nhật: *([0-9-]+).*/\1/p' <<< "$1"
}

is_open() {
  [ "$1" = Draft ] || [ "$1" = Active ]
}

print_row() {
  printf '%-11s %-11s %-52s %s\n' "$1" "$2" "$3" "$4"
}

base=$repo
if ! git -C "$base" fetch --quiet origin < /dev/null; then
  echo "warning: fetch failed, showing the last fetched origin/master" >&2
fi

print_row STATUS UPDATED PLAN SOURCE
index=$(git -C "$base" show origin/master:docs/plans/README.md)
warnings=()

while read -r path; do
  file=$(basename "$path")
  header=$(git -C "$base" show "origin/master:$path" | header_of)
  status=$(status_in "$header")
  if is_open "$status" || [ -n "$show_all" ]; then
    print_row "${status:-?}" "$(updated_in "$header")" "$file" origin/master
  fi
  indexed=$(grep -F "| [$file]" <<< "$index" | awk -F'|' '{gsub(/ /, "", $3); print $3}' || true)
  if [ "$indexed" != "$status" ]; then
    warnings+=("$file: header says '${status:-none}', index says '${indexed:-missing}'")
  fi
done < <(git -C "$base" ls-tree --name-only origin/master docs/plans/ | grep '/[0-9].*\.md$')

while read -r dir; do
  fork=$(git -C "$dir" merge-base HEAD origin/master)
  source="$(basename "$dir"):$(git -C "$dir" symbolic-ref --quiet --short HEAD || echo detached)"
  while read -r path; do
    [ -f "$dir/$path" ] || continue
    header=$(header_of < "$dir/$path")
    print_row "$(status_in "$header")" "$(updated_in "$header")" "$(basename "$path")" "$source"
  done < <({
    git -C "$dir" diff --name-only "$fork" -- docs/plans
    git -C "$dir" ls-files --others --exclude-standard -- docs/plans
  } | grep '/[0-9].*\.md$' | sort -u || true)
done < <(clones)

for warning in ${warnings[@]+"${warnings[@]}"}; do
  echo "warning: $warning"
done
