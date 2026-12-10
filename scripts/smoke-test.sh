#!/usr/bin/env bash
# Startet für eine Minecraft-Version einen headless Dev-Server, spawnt die Entities/Blöcke,
# auf die Outbound-Mixins zielen, stoppt den Server und prüft danach:
#   1. ob im Log Mixin-/Exception-Fehler stehen,
#   2. welche Mixin-Zielklassen nie geladen (also auch nie gepatcht) wurden.
#
# Aufruf:  JAVA_HOME=/pfad/zu/jdk-25 scripts/smoke-test.sh 26.4
set -u
version=${1:?Minecraft-Version angeben, z. B. 26.4}
root=$(cd "$(dirname "$0")/.." && pwd)
work=$(mktemp -d)
log="$work/server.log"
cd "$root"

run="versions/$version/run"
mkdir -p "$run"
echo "eula=true" > "$run/eula.txt"
[ -f "$run/server.properties" ] || printf 'online-mode=false\nspawn-protection=0\nserver-port=25599\n' > "$run/server.properties"

# Mixin-Ziele aus den @Mixin-Annotationen bestimmen (einfache Namen über die Imports auflösen).
python3 - > "$work/targets.txt" <<'EOF'
import glob, re
for f in sorted(glob.glob('src/main/java/net/noblebrains/outbound/mixin/*.java')):
    s = open(f).read()
    arg = re.search(r'^@Mixin\((.*?)\)\s*$', s, re.M).group(1)
    named = re.search(r'"([^"]+)"', arg)
    if named:
        print(named.group(1).replace('/', '.'))
        continue
    name = re.search(r'([\w.]+)\.class', arg).group(1)
    outer, _, inner = name.partition('.')
    imp = re.search(r'^import ([\w.]+\.' + outer + r');', s, re.M).group(1)
    print(imp + ('$' + inner if inner else ''))
EOF

{
  for _ in $(seq 1 300); do grep -q 'Done (' "$log" 2>/dev/null && break; sleep 1; done
  for c in "summon minecraft:shulker ~ ~ ~" "summon minecraft:ender_dragon ~ ~20 ~" "summon minecraft:turtle ~ ~ ~" \
           "summon minecraft:enderman ~ ~ ~" "summon minecraft:minecart ~ ~ ~" "summon minecraft:snowball ~ ~2 ~" \
           "summon minecraft:skeleton ~ ~ ~" "outbound" "save-all" "stop"; do
    echo "$c"; sleep 2
  done
} | JAVA_TOOL_OPTIONS="-Xlog:class+load=info:file=$work/classes-%p.txt" \
    timeout 600 ./gradlew ":$version:runServer" --args=nogui --console=plain > "$log" 2>&1

echo "== Fehler im Log ($log)"
grep -n -i -E "mixin.*(error|fail)|InvalidInjection|InjectionError|Critical injection|Exception|Caused by" "$log" | head -20 || true
grep -q 'Done (' "$log" && echo "Server gestartet: ja" || echo "Server gestartet: NEIN"

echo "== Mixin-Ziele, die nicht geladen wurden (im Bytecode von Hand prüfen)"
classes=$(grep -l "net.minecraft.server.MinecraftServer " "$work"/classes-*.txt 2>/dev/null | head -1)
while read -r target; do
  grep -q "\] $target source" "$classes" || echo "  $target"
done < "$work/targets.txt"
