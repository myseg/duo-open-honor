# Apró Figyelő

Android-alkalmazás, amely figyel egy HardverApró-kategóriát, és értesítést
küld, ha a megadott ártartományban új hirdetés jelenik meg. Alapból az
**Xbox Series S** kategóriát figyeli **110 000 – 150 000 Ft** között:

https://hardverapro.hu/aprok/szoftver_jatek/xbox/xbox_series/xbox_series_s/index.html

## Mit csinál

- 15 / 30 / 60 percenként letölti a kategória listáját (egyetlen oldal), és
  kiolvassa a hirdetések címét, árát, helyét és idejét.
- Értesít, ha egy hirdetés **először kerül a tartományba**: ez lehet új
  hirdetés, vagy egy régebbi, amelynek az ára lecsökkent a tartományba.
  Az értesítésre koppintva a hirdetés megnyílik a böngészőben.
- Az első ellenőrzéskor a már fent lévő hirdetésekről nem küld értesítést,
  csak kilistázza őket. Ugyanez történik, ha átállítod az árat vagy az oldalt.
- A „Keresem” és „Csere” árú hirdetések kimaradnak. A vételi hirdetéseket
  („Keresek Xbox Series S-t…”), amelyeknek van ára, a cím alapján szintén
  kihagyja (kikapcsolható).
- A jegelt (felfüggesztett) hirdetések halványan látszanak a listában, de
  értesítést nem küldenek, amíg nem oldják fel a jegelést.
- Egyszerre legfeljebb 5 külön értesítést küld, efölött egy összesítőt.

Az oldal első látogatáskor sütikkel egy rövid átirányításon visz végig
(auth.rios.hu). Az app ezeket a sütiket elmenti, így a további ellenőrzések
már egyetlen kérésből állnak.

## Telepítés

1. Töltsd le az `app-release.apk` fájlt (a GitHub Actions „Build Apró Figyelő”
   futásának `AproFigyelo-apk` artifactjából, vagy fordítsd le magad).
2. Telefonon engedélyezd az ismeretlen forrásból való telepítést annak az
   alkalmazásnak, amivel megnyitod (pl. Fájlok, Chrome), és telepítsd.
3. Első indításkor engedélyezd az értesítéseket.
4. Ajánlott: **Akkumulátor-optimalizálás kikapcsolása** gomb. Enélkül
   egyes telefonok (Xiaomi, Samsung, Huawei…) ritkábban futtatják a
   háttérellenőrzést.

Android 8.0 (API 26) vagy újabb kell.

## Korlátok

- Az Android legfeljebb 15 percenként engedi az időzített háttérmunkát. Ha a
  telefon hosszabban áll kikapcsolt kijelzővel (Doze), az ellenőrzés később
  futhat le.
- Az app a weboldal HTML-jét olvassa. Ha a HardverApró megváltoztatja az oldal
  felépítését, az app hibát jelez („Nem található hirdetéslista…”), és
  frissíteni kell az `AdParser.kt` fájlt.

## Fordítás

JDK 17+ és Android SDK (platform 35) kell.

```sh
cd aprofigyelo
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit tesztek (Robolectric: JDK 21)
APROFIGYELO_LIVE=1 ./gradlew testDebugUnitTest   # + éles teszt a valódi oldallal
```

A release APK a debug kulccsal van aláírva, ha nincs `keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Más kulccsal
aláírt verzióra frissítés előtt a régit le kell törölni.
