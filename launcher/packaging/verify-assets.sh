#!/usr/bin/env bash
set -euo pipefail

version="$1"
directory="$2"
[[ "$version" =~ ^[A-Za-z0-9][A-Za-z0-9._-]{0,99}$ ]] || exit 1

assets=(
  "space-invaders-${version}.zip"
  "space-invaders-${version}.jar"
  "space-invaders-launcher.jar"
  "space-invaders-launcher-${version}-windows-x64.zip"
  "space-invaders-launcher-${version}-linux-x64.tar.gz"
  "space-invaders-launcher-${version}-macos-arm64.dmg"
  "space-invaders-launcher-${version}-macos-x64.dmg"
)

cd "$directory"
for asset in "${assets[@]}"; do
  test -s "$asset" || { echo "Missing or empty release asset: $asset" >&2; exit 1; }
  test -s "$asset.sha256" || { echo "Missing or empty checksum: $asset.sha256" >&2; exit 1; }
  read -r digest filename < "$asset.sha256"
  [[ "$digest" =~ ^[a-f0-9]{64}$ && "$filename" == "$asset" ]] || {
    echo "Invalid checksum entry: $asset.sha256" >&2
    exit 1
  }
  sha256sum --check --strict "$asset.sha256"
done

# Unfold manifest continuation lines before checking the bootstrap payload contract.
manifest=$(unzip -p space-invaders-launcher.jar META-INF/MANIFEST.MF | tr -d '\r' |
  awk '/^ / { line = line substr($0, 2); next } NR > 1 { print line } { line = $0 } END { print line }')
for attribute in "Main-Class: launcher.Bootstrap" "Implementation-Version: $version" \
  "Launcher-Protocol: 1" "Launcher-Java: 17"; do
  grep -Fxq "$attribute" <<< "$manifest" || {
    echo "Invalid launcher manifest: $attribute" >&2
    exit 1
  }
done
