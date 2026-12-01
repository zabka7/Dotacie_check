# Monitor aktualít

Minimálna Android aplikácia v Kotline, ktorá pomocou WorkManager kontroluje stránku aktualít raz za 24 hodín (predvolene). Pri novej aktualite zobrazí Android notifikáciu; pri nezmenenom stave oznámi, že nová aktualita nie je. Prvá úspešná kontrola vytvorí východiskový stav a nehlási existujúce články ako nové.

URL a interval (1–168 hodín) možno zmeniť v aplikácii. WorkManager spúšťa úlohy približne v nastavenom intervale; Android môže ich vykonanie kvôli šetreniu batérie odložiť. História kontrol, výsledky a najnovší dátum sa ukladajú lokálne.

Notifikácia sa po kliknutí otvorí v aplikácii a zmizne z panela. Aplikácia používa vlastnú zelenú ikonu aktualít v štýle dokumentu s listom.

## Zostavenie APK

Vyžaduje sa JDK 17+ a Android SDK s Android SDK Platform 35. Premenná `ANDROID_HOME` (prípadne `ANDROID_SDK_ROOT`) musí ukazovať na priečinok SDK.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew assembleDebug
```

APK bude v `app/build/outputs/apk/debug/app-debug.apk`.

Testy parsera možno spustiť príkazom:

```bash
./gradlew testDebugUnitTest
```

## Parsovanie ďalších stránok

Každý zdroj má implementovať `NewsParser` v `parser/` a byť zaregistrovaný v `NewsParserRegistry`. Worker vyberá implementáciu podľa URL; parser Zelenej domácnostiam číta dátum z `time` a názov/odkaz z `h2 a` v kartách `data-elementor-type="loop-item"`.
