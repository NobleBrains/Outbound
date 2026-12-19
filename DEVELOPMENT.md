# Entwicklung: mehrere Minecraft-Versionen

Outbound baut alle unterstützten Minecraft-Versionen aus **einem** Quellbaum, mit [Stonecutter](https://stonecutter.kikugie.dev/).
Jede Version ist ein eigenes Gradle-Unterprojekt (`:26.3`, `:26.4.1`, …) und erzeugt ihr eigenes Jar `outbound-<mod>+<mc>.jar`.

## Aufbau

| Datei | Inhalt |
| :--- | :--- |
| `settings.gradle.kts` | Liste aller Versionen (`versions(...)`) und `vcsVersion` (der Stand, der in Git liegt) |
| `stonecutter.gradle.kts` | Loom-Version für alle, `stonecutter active "…"` (welche Version gerade in `src/` steht) |
| `build.gradle.kts` | Gemeinsames Build-Skript, läuft einmal pro Version |
| `gradle.properties` | Mod-Version, Gruppe, ID |
| `versions/<mc>/gradle.properties` | Fabric Loader, Fabric API und `mod.mc_dep` (der `minecraft`-Eintrag in `fabric.mod.json`) |
| `src/.../compat/VersionCompat.java` | Alle **API-Unterschiede** zwischen Versionen, z. B. umbenannte Konstanten oder Argument-Typen |

Das Build-Skript erkennt obfuskierte Versionen (vor 26.1) automatisch. Es nutzt dann `fabric-loom-remap` mit Mojang-Mappings und Java 21. Weil der Code überall Mojang-Namen verwendet, sind ältere Versionen ohne Umschreiben der Namen möglich.

## Versionsabhängiger Code

Stonecutter-Kommentare schalten Code pro Version ein oder aus. Für die gerade nicht aktive Version steht der Code in `/* … */`:

```java
//? if <26.4 {
public boolean fixEnderDragonFlight = true;
//?}

//? if >=26.4 {
return BooleanArgument.bool();
//?} else {
/*return BoolArgumentType.bool();
*///?}
```

Regeln:
- **API-Unterschiede** (umbenannt, verschoben) gehören nach `VersionCompat`, nicht verstreut in Feature-Code.
- **Backports** (Features, die eine spätere Vanilla-Version selbst mitbringt) werden mit `//? if <VERSION {` umschlossen. Das betrifft Config-Feld, Befehl, Mixin, Helper und Test. Mit `grep -rn "//? if <" src` findet man alle.
- Kommentare nie von Hand zwischen `/* */` hin- und herschieben. Dafür gibt es den Stonecutter-Task (siehe unten).

## Arbeiten an einer bestimmten Version

```bash
./gradlew "Set active project to 26.3"   # src/ auf 26.3 umschalten (IDE sieht dann 26.3)
./gradlew "Reset active project"         # zurück auf vcsVersion – VOR JEDEM COMMIT
```

## Bauen und Testen

```bash
./gradlew build                 # alle Versionen bauen + Unit-Tests
./gradlew :26.4.1:build           # nur eine Version
./gradlew buildAndCollect       # alle Jars nach build/libs/ (macht auch der Release-Workflow)
scripts/smoke-test.sh 26.4.1.1 # headless Server starten, Mixin-Fehler und ungeladene Mixin-Ziele melden
```

`outbound.mixins.json` hat `"required": true` und `defaultRequire: 1`. Ein Mixin, das nicht mehr passt, **crasht** deshalb beim Laden seiner Zielklasse, statt still nichts zu tun. Der Smoke-Test listet die Ziele auf, die ohne Spieler nicht geladen werden. Diese im Bytecode prüfen, z. B.:

```bash
javap -c -p -cp ~/.gradle/caches/fabric-loom/<mc>/minecraft-extracted_server.jar net.minecraft.world.level.portal.PortalShape
```

## Checkliste: neue Minecraft-Version hinzufügen

1. Versionen nachschlagen:
   - Minecraft: `https://meta.fabricmc.net/v2/versions/game`
   - Loader: `https://meta.fabricmc.net/v2/versions/loader`
   - Fabric API: `https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml`
   - Loom: `https://maven.fabricmc.net/net/fabricmc/fabric-loom/maven-metadata.xml`
2. `versions/<neu>/gradle.properties` anlegen (Loader, Fabric API, `mod.mc_dep=~<neu>`).
3. In `settings.gradle.kts` die Version zu `versions(...)` hinzufügen. Bei neuester Version auch `vcsVersion` und in `stonecutter.gradle.kts` `active` setzen.
4. Falls Loom/Gradle zu alt sind: Loom in `stonecutter.gradle.kts` anheben, Gradle per `gradle/wrapper/gradle-wrapper.properties` (Loom meldet die Mindestversion selbst).
5. `./gradlew :<neu>:build` und die Compile-Fehler beheben, dabei Unterschiede in `VersionCompat` kapseln.
6. **Changelog der neuen Version nach Backports durchsuchen**, die Outbound schon hat. Diese mit `//? if <neu {` ausklammern und in der README als „nur bis …“ markieren.
7. `scripts/smoke-test.sh <neu>` und die gemeldeten, ungeladenen Ziele im Bytecode prüfen.
8. `./gradlew "Reset active project"`, dann `./gradlew build` (alle Versionen grün?), README „Supported Minecraft versions“ anpassen.
9. `mod.version` erhöhen, committen, Tag `v<version>` pushen. Der Release-Workflow hängt alle Jars an.

## Ältere Version hinzufügen

Wie oben, aber `vcsVersion`/`active` bleiben. Bei Versionen vor 26.1 kommt Java 21 dazu (siehe `build.gradle.kts`). Java-25-Sprachfeatures im gemeinsamen Code sind dann nicht erlaubt, oder müssen per Stonecutter umschlossen werden.

## Tooling-Stand (2026-12-10)

Stonecutter 0.10.1 · Fabric Loom 1.20.1 · Gradle 9.9.4 · Java 25
