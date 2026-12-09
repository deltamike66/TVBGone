# TV-B-Gone for Android

*[Leggi in italiano](#tv-b-gone-per-android-italiano)*

An Android app that turns a phone with an infrared blaster into a
[TV-B-Gone](https://www.tvbgone.com/): it sends, one after the other, the
POWER codes of hundreds of TV models, switching off the TVs around you.

<p align="center">
  <img src="docs/screenshots/1_pronto.jpg" width="200" alt="Ready">
  <img src="docs/screenshots/2_invio.jpg" width="200" alt="Sending">
  <img src="docs/screenshots/3_pausa.jpg" width="200" alt="Paused">
  <img src="docs/screenshots/4_info.jpg" width="200" alt="About">
</p>

## Requirements

- An Android phone with a built-in **IR emitter** (many Xiaomi, Redmi and POCO
  phones have one, for example the POCO X7 Pro)
- Android 7.0 (API 24) or newer

The app can only be installed on phones that have an IR emitter.

## Installing

### Google Play

<a href="https://play.google.com/store/apps/details?id=io.github.deltamike66.tvbgone"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="80" alt="Get it on Google Play"></a>

The easiest way: install it from
[Google Play](https://play.google.com/store/apps/details?id=io.github.deltamike66.tvbgone)
and it will update automatically.

### Download the APK

Download `TVBGone-<version>.apk` from the
[latest release](https://github.com/deltamike66/TVBGone/releases/latest), open
it on the phone and allow installs from unknown sources.

> Upgrading from 1.0: version 1.1 has a new package name, so it cannot update
> 1.0. Uninstall 1.0 first, then install the new version.

> The Google Play version and the APK from the releases are the same app, but
> they are signed with different keys and cannot update each other: to switch
> from one to the other, uninstall the app first.

### Build from source

1. Install [Android Studio](https://developer.android.com/studio)
2. Clone the repository and open it in Android Studio
3. Build the APK from the terminal:
   ```
   ./gradlew assembleDebug
   ```
4. The APK is at `app/build/outputs/apk/debug/app-debug.apk`. Copy it to the
   phone and install it, allowing installs from unknown sources.

You can also connect the phone with USB debugging enabled and press **Run** in
Android Studio.

> Do not sideload the APK in `app/build/intermediates/`: when Android Studio
> builds it for a specific device (for example an emulator) it may contain only
> that device's native libraries and the `testOnly` flag, so other phones
> refuse it as "not compatible".

## Using the app

1. Choose the region: **Europe**, **America** or **All** (Europe first, then
   the American codes not already sent)
2. Point the top of the phone (where the IR emitter is) at the TVs
3. Press **GO!**. The ring around the button shows the progress, and the panel
   below shows the code being sent and the counters:
   - **sent**: codes transmitted
   - **skipped**: codes the phone cannot transmit (see below)
   - **errors**: codes the IR emitter failed to send
4. Press **STOP** to pause. **RESUME** continues from where it stopped,
   **↺ Start over** goes back to the first code. Changing region while paused
   also starts over.

The interface is in English, or in Italian if the phone is set to Italian. On
Android 13 and newer you can also pick the language for this app only, in
Settings → Apps → TVBGone → Language.

A full run of the European codes takes about a minute. The screen stays on
while sending.

### Carrier frequencies

Each code has its own carrier frequency (30-60 kHz). Many phones declare only a
few fixed frequencies (for example 38000 Hz and 40000 Hz). When a code's
frequency is not supported, the app sends it on the nearest supported one, if
it is within 10%: TV receivers tolerate that much, at most with a little less
range. Codes with no carrier, or too far from any supported frequency, are
skipped. The supported frequencies are shown at the bottom of the screen.

## Updating the codes

The codes come from `fonti/WORLDcodes.cpp` (TV-B-Gone firmware). To regenerate
the files in `app/src/main/assets/`:

```
python3 strumenti/converti_codici.py fonti/WORLDcodes.cpp app/src/main/assets
```

## Credits and license

- **IR codes**: TV-B-Gone WORLDcodes by Mitch Altman, Limor Fried and others,
  licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
  The converted files in `app/src/main/assets/` are distributed under the same
  license.
- **App source code**: [MIT License](LICENSE).
- TV-B-Gone was invented by Mitch Altman of
  [Cornfield Electronics](https://www.cornfieldelectronics.com/); see also
  [tvbgone.com](https://www.tvbgone.com/). TV-B-Gone is a trademark of its
  respective owner. This is an unofficial app, published with the kind
  permission of Mitch Altman, who allowed the use of the name and the graphic.

## Privacy

The app collects no data and does not use the internet: see the
[privacy policy](https://deltamike66.github.io/TVBGone/privacy).

## Responsible use

Use it for fun and with good sense: do not switch off TVs where they serve a
purpose (hospitals, information displays, someone watching the match...).

---

# TV-B-Gone per Android (italiano)

*[Read in English](#tv-b-gone-for-android)*

Un'app Android che trasforma un telefono con emettitore infrarossi in un
[TV-B-Gone](https://www.tvbgone.com/): invia uno dopo l'altro i codici POWER di
centinaia di modelli di televisori, spegnendo le TV intorno a te.

<p align="center">
  <img src="docs/screenshots/1_pronto.jpg" width="200" alt="Pronto">
  <img src="docs/screenshots/2_invio.jpg" width="200" alt="Invio in corso">
  <img src="docs/screenshots/3_pausa.jpg" width="200" alt="In pausa">
  <img src="docs/screenshots/4_info.jpg" width="200" alt="Informazioni">
</p>

## Requisiti

- Un telefono Android con **emettitore IR** integrato (ce l'hanno molti
  Xiaomi, Redmi e POCO, per esempio il POCO X7 Pro)
- Android 7.0 (API 24) o successivo

L'app si installa solo sui telefoni che hanno l'emettitore IR.

## Installazione

### Google Play

<a href="https://play.google.com/store/apps/details?id=io.github.deltamike66.tvbgone&hl=it"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/it_badge_web_generic.png" height="80" alt="Disponibile su Google Play"></a>

Il modo più semplice: installala da
[Google Play](https://play.google.com/store/apps/details?id=io.github.deltamike66.tvbgone&hl=it)
e si aggiornerà da sola.

### Scaricare l'APK

Scarica `TVBGone-<versione>.apk` dall'[ultima
release](https://github.com/deltamike66/TVBGone/releases/latest), aprilo sul
telefono e autorizza l'installazione da origini sconosciute.

> Se hai la 1.0: dalla versione 1.1 il nome del pacchetto è cambiato, quindi
> non può aggiornare la 1.0. Disinstalla prima la 1.0, poi installa la nuova
> versione.

> La versione di Google Play e l'APK delle release sono la stessa app, ma sono
> firmate con chiavi diverse e non possono aggiornarsi a vicenda: per passare
> dall'una all'altra disinstalla prima l'app.

### Compilare dai sorgenti

1. Installa [Android Studio](https://developer.android.com/studio)
2. Clona il repository e aprilo in Android Studio
3. Compila l'APK da terminale:
   ```
   ./gradlew assembleDebug
   ```
4. L'APK si trova in `app/build/outputs/apk/debug/app-debug.apk`. Copialo sul
   telefono e installalo, autorizzando le origini sconosciute.

In alternativa collega il telefono con il debug USB attivo e premi **Run** in
Android Studio.

> Non installare a mano l'APK in `app/build/intermediates/`: quando Android
> Studio lo compila per un dispositivo preciso (per esempio un emulatore) può
> contenere solo le librerie native di quel dispositivo e il flag `testOnly`,
> e gli altri telefoni lo rifiutano come "non compatibile".

## Come si usa

1. Scegli la zona: **Europa**, **America** o **Tutte** (prima i codici
   europei, poi quelli americani non già inviati)
2. Punta la parte alta del telefono (dove c'è l'emettitore IR) verso le TV
3. Premi **VIA!**. L'anello intorno al pulsante mostra l'avanzamento e il
   riquadro sotto mostra il codice in invio e i contatori:
   - **inviati**: codici trasmessi
   - **saltati**: codici che il telefono non può trasmettere (vedi sotto)
   - **errori**: codici che l'emettitore IR non è riuscito a inviare
4. Premi **STOP** per mettere in pausa. **RIPRENDI** continua da dove si era
   fermato, **↺ Ricomincia** torna al primo codice. Anche cambiare zona durante
   la pausa fa ricominciare da capo.

Un giro completo dei codici europei dura circa un minuto. Durante l'invio lo
schermo resta acceso.

L'interfaccia è in italiano se il telefono è impostato in italiano, altrimenti
in inglese. Da Android 13 si può anche scegliere la lingua solo per questa
app, in Impostazioni → App → TVBGone → Lingua.

### Frequenze portanti

Ogni codice ha la sua frequenza portante (30-60 kHz). Molti telefoni dichiarano
solo poche frequenze fisse (per esempio 38000 Hz e 40000 Hz). Quando la
frequenza di un codice non è supportata, l'app lo invia su quella supportata
più vicina, se lo scarto è entro il 10%: i ricevitori delle TV lo tollerano, al
massimo con un po' meno portata. I codici senza portante, o troppo lontani da
ogni frequenza supportata, vengono saltati. Le frequenze supportate sono
indicate in fondo alla schermata.

## Aggiornare i codici

I codici vengono da `fonti/WORLDcodes.cpp` (firmware di TV-B-Gone). Per
rigenerare i file in `app/src/main/assets/`:

```
python3 strumenti/converti_codici.py fonti/WORLDcodes.cpp app/src/main/assets
```

## Riconoscimenti e licenza

- **Codici IR**: TV-B-Gone WORLDcodes di Mitch Altman, Limor Fried e altri,
  con licenza [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
  I file convertiti in `app/src/main/assets/` sono distribuiti con la stessa
  licenza.
- **Codice sorgente dell'app**: [licenza MIT](LICENSE).
- TV-B-Gone è stato inventato da Mitch Altman di
  [Cornfield Electronics](https://www.cornfieldelectronics.com/); vedi anche
  [tvbgone.com](https://www.tvbgone.com/). TV-B-Gone è un marchio del rispettivo
  proprietario. Questa è un'app non ufficiale, pubblicata con il gentile
  permesso di Mitch Altman, che ha autorizzato l'uso del nome e della grafica.

## Privacy

L'app non raccoglie dati e non usa internet: vedi l'[informativa sulla
privacy](https://deltamike66.github.io/TVBGone/privacy#informativa-sulla-privacy).

## Uso responsabile

Usala per divertimento e con buon senso: non spegnere le TV dove servono
(ospedali, schermi informativi, qualcuno che sta guardando la partita...).
