#!/usr/bin/env bash
set -euo pipefail
if [[ $# -lt 1 ]]; then echo "Usage: $0 /path/to/server [world-name]"; exit 2; fi
server_root="$(cd "$1" && pwd)"
world_name="${2:-world}"
project_root="$(cd "$(dirname "$0")/.." && pwd)"
jar_file="$(find "$project_root/build/libs" -maxdepth 1 -name 'forager-paper-*.jar' -type f | sort | tail -n 1)"
datapack_file="$(find "$project_root/build/distributions" -maxdepth 1 -name 'forager-datapack-*.zip' -type f | sort | tail -n 1)"
[[ -n "$jar_file" && -n "$datapack_file" ]] || { echo "Build artifacts are missing. Run ./gradlew build first."; exit 1; }
mkdir -p "$server_root/plugins" "$server_root/$world_name/datapacks"
backup="$server_root/backups/forager-plugin-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$backup"
find "$server_root/plugins" -maxdepth 1 -name 'forager-paper-*.jar' -type f -exec mv {} "$backup/" \;
find "$server_root/$world_name/datapacks" -maxdepth 1 -name 'forager-datapack-*.zip' -type f -exec mv {} "$backup/" \;
cp "$jar_file" "$server_root/plugins/"
cp "$datapack_file" "$server_root/$world_name/datapacks/"
echo "Installed the plugin and datapack. Host/configure the resource pack, then restart Paper."
