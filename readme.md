# HexTweaks for NeoForge 26.3

**Unofficial port for Minecraft 26.3, NeoForge 26.3.0.98 through 26.3.0.102 and Java 25.** All credit for the original project goes to its original owners, authors and credited contributors. [Original project](https://github.com/walksanatora/HexTweaks) · [Pinned source and original notices](https://github.com/walksanatora/HexTweaks/tree/47fe59b304d979041c64c1d24ee7ca5916323b29)

Please do not open pull requests on this fork. Send proposed changes for the original project to its maintainers under their contribution rules. Report problems specific to the NeoForge 26.3 port in this fork’s issue tracker when enabled. See the original material below for its authors, artist, translation, and contributor credits and relative asset links. Recorded attribution: Walksanator (2023)

## Build the port

From the root of a local checkout of the `neoforge-26.3` branch, use JDK 25 and the Gradle wrapper in `port/`. Guide conversion also uses Python 3. The first build needs network access for the wrapper, plugins and ordinary Gradle dependencies.

Set `HEXPORT_MAVEN` to a Maven directory containing the exact paths and SHA-256 values in the [build-input lock](port/dependency-lock.json). Use the pinned Hex Casting JAR and POM and any additional files listed for this project. The historical HexPort-produced artifacts are currently available through the local build-input kit. A fresh checkout needs access to those exact files before it can build.

```sh
cd port
./gradlew "-PhexLocalMaven=${HEXPORT_MAVEN:?Set HEXPORT_MAVEN to the extracted maven directory}" :jar
```

In Windows PowerShell, run `cd port` followed by `.\gradlew.bat "-PhexLocalMaven=$env:HEXPORT_MAVEN" :jar`. The gameplay JAR appears in `port/build/libs/` relative to the repository root. Copy that JAR and its required mods into a fresh NeoForge 26.3.0.98 through 26.3.0.102 profile’s `mods/` directory.

### Required runtime dependencies

- Hex Casting `[1.0.0]`
- Kotlin for Forge `[6.4.0,)`

### Optional runtime integrations

Hexal for slipway sacrifice

### Pinned local build and verification inputs

- `at.petrak.hexcasting:hexcasting:1.0.0+26.3.r34.e4eb6b46ee9b` (pinned-base)

## Notices

The original [LICENCE](LICENCE) retains the MIT terms and the verbatim `Copyright (c) 2023 Walksanator` notice. The port uses that notice and the pinned Forge MIT declaration. The pinned Fabric WTFPL declaration remains in the original source tree. [Port provenance](port/PORT-SOURCE.json)


## Original upstream documentation

# Hextweaks
run `python3 doc/collate_data.py common/src/main/resources common/src/main/java hextweaks thetweakedbook doc/template.html doc/docs.html doc/data.json` from root to generate documentation

hexpaths.py modified from a script found on [discord](https://discord.com/channels/936370934292549712/950847275549229086/1086407639501656116)
## Acceptance fixture

Build HexOverpowered independently and stage its gameplay JAR as
`org.hexcasting.addons.fixture:hexoverpowered:0.12.3+26.3.1` in the supplied
Maven repository. The fixture also compiles against
`com.klikli_dev:modonomicon-26.3-neoforge:2.23.1`. Use the matching producer
JARs in the corresponding acceptance runtime profile.

## Build inputs from public sources

To prepare the locked dependencies from public sources, use the [Hex Casting bootstrap](https://github.com/Dustin-Wleczyk/HexMod/blob/neoforge-26.3/port/README.md#build-from-source) with this port and its producer checkouts. Pass its Maven directory to the documented wrapper command.
