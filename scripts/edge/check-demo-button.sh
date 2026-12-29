#!/usr/bin/env bash
# The "Use demo account" button belongs to test builds only.
#   check-demo-button.sh present <apk>...        fails unless each file has it (proves the check can see it)
#   check-demo-button.sh absent  <apk|aab>...    fails if any file has it
set -euo pipefail
want=$1
shift
[ $# -gt 0 ] || { echo "::error::no files to check"; exit 1; }
for file in "$@"; do
  [ -s "$file" ] || { echo "::error::$file is missing"; exit 1; }
  dir=$(mktemp -d)
  unzip -q "$file" -d "$dir"
  dex=$(find "$dir" -name '*.dex' | wc -l)
  [ "$dex" -gt 0 ] || { echo "::error::no dex files in $file"; exit 1; }
  for marker in "demo-account.json" "Use demo account" "DemoAccountButton"; do
    if grep -rqaF -- "$marker" "$dir"; then found=yes; else found=no; fi
    echo "$file: \"$marker\" found=$found ($dex dex files)"
    if [ "$want" = present ] && [ "$found" = no ]; then echo "::error::$file lacks \"$marker\""; exit 1; fi
    if [ "$want" = absent ] && [ "$found" = yes ]; then echo "::error::$file contains \"$marker\""; exit 1; fi
  done
  rm -rf "$dir"
done
