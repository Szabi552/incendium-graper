# Incendium Structure Finder (Fabric, 1.21.1)

Kliensoldali mod: HUD-nyíl mutatja a legközelebbi Incendium-struktúra irányát és
távolságát, illetve ha a struktúra chunkja már generálódott, egy narancssárga,
falon is átlátszó ("glow") drótváz-doboz jelöli a helyét.

## FONTOS KORLÁT

A pontos keresés (a vanilla `/locate` parancs algoritmusával) **csak
singleplayer / saját host-olt világban** működik, mert csak ott éri el a kliens
a világ seedjét és a struktúra-elhelyezési szabályokat. Idegen multiplayer
szerveren ez az információ nincs a kliens birtokában, így ott nem fog találatot
adni — ez nem "hack" idegen szerverek ellen, csak egy lokális kereső eszköz.

Ha nincs telepítve az Incendium mod is, nem lesz mit keresni (nincsenek
`incendium:` névterű struktúrák regisztrálva), a HUD ilyenkor "nincs adat"
üzenetet ír ki.

## Build lépések (nálad, mert itt nincs internet-hozzáférésem)

**FONTOS:** ebben a csomagban nincs benne a Gradle wrapper (`gradlew`,
`gradlew.bat`, `gradle-wrapper.jar`), mert az utóbbi bináris fájl, amit
internet nélkül nem tudtam letölteni. Ezt neked kell pótolnod, kétféleképp:

- **A) IntelliJ IDEA-val (ajánlott):** telepítsd az "Minecraft Development"
  plugint, majd `File → Open` a projekt mappára. Az IDE felismeri a
  Fabric Loom projektet és automatikusan legenerálja a hiányzó wrapper
  fájlokat build közben.
- **B) Kézzel, ha van már telepített Gradle-öd:** a projekt gyökerében futtasd:
  ```
  gradle wrapper --gradle-version 8.8
  ```
  Ez legenerálja a `gradlew`/`gradlew.bat`/`gradle-wrapper.jar` fájlokat,
  utána onnantól `./gradlew build`-et használhatsz.

Lépések:

1. Telepíts Java 21-et (pl. Temurin 21).
2. Nyisd meg a projekt mappát, és ellenőrizd a `gradle.properties`-ben lévő
   verziószámokat a https://fabricmc.net/develop/template/ oldalon (Minecraft
   verzió, Yarn mapping build, Fabric Loader, Fabric API — ezek gyakran
   frissülnek, és a jelenlegi értékek 1.21.1-hez lettek beállítva; ha nálad
   más a pontos verzió, itt kell módosítani).
3. A wrapper pótlása után, terminálban a projekt gyökerében:
   ```
   ./gradlew build
   ```
   (Windows-on `gradlew.bat build`.)
4. A kész `.jar` a `build/libs/incendium-finder-1.0.0.jar` helyen jön létre
   (a `-sources.jar` és `-dev.jar` fájlokat nem kell használni, csak a simát).

## Telepítés a Modrinth App-ba

1. Nyisd meg a Modrinth App-ot, válaszd ki azt a profilt (instance-t), ahol
   Fabric 1.21.1 + Incendium fut.
2. A profil "Mods" fülén kattints a mappa ikonra (vagy nyisd meg fájlkezelőben
   a profil `mods` mappáját), és másold be a lépés 4-ben kapott `.jar` fájlt.
3. Indítsd újra a profilt.

## Ha a build hibát dob API-eltérés miatt

A Minecraft belső (Yarn) mappingjei verziónként kicsit változnak, ezért
előfordulhat, hogy 1-2 metódusnév (pl. `locateStructure`, `getStructureAt`,
`begin`/`end` a `Tessellator`-on) másképp hívódik a te pontos verziódban. Ha
ilyen hibát kapsz:

- Nyisd meg a fájlt IDE-ben (pl. IntelliJ + Minecraft Development plugin),
  és az autocomplete/`Ctrl+Space` megmutatja a helyes aktuális nevet az adott
  mapping verzióban.
- Küldd el nekem a pontos hibaüzenetet, és kijavítom a kódot rá.

## Fájlok

- `IncendiumFinderClient.java` — belépési pont, eseményfeliratkozások
- `StructureLocator.java` — a struktúra-keresés logikája
- `HudCompassRenderer.java` — a képernyő tetején megjelenő irány-nyíl
- `GlowBoxRenderer.java` — a falon átlátszó glow doboz kirajzolása
