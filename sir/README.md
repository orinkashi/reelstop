# Sir 🏃🚲 – app dyal jri l Sony SmartWatch 3

Kaysjjel l jri wla l bicyclette b GPS dyal l montre (bla telephone), w kaykhrrej fichier **GPX** li kat-uploadih l Strava.

## Kifach katkhdem
- **BDA** → kaybda tasjil (l montre katvibrer). **PAUSE / KMMEL** bach twqef w tkmmel.
- **SALI (ghbes)** → ghbes 3lih chwiya bach tsali w tsjjel.
- Kliki 3la **🏃 Jri ⇄** 9bel ma tbda bach tbddel l **🚲 Bicyclette** (km/h f blast min/km).
- **📋 Historique** (7da Jri) → ga3 l kherjat, kliki 3la wa7da tchouf l circuit, l masafa, l we9t, l vitesse w tarikh.
- **📲 Sifet l tilifoun** (f Historique) → kaysifet l kherjat l l'app dyal tilifoun (dossier `sir-phone/`) b Bluetooth, bla appairage.
- **🏆 Record**: ila drti nfs l masafa f we9t 9ell mn 9bel, l montre katvibrer bzaf w katgoullik Congratulations.
- L montre katvibrer f kol kilometre.

## Installation (mrra wa7da)
1. F l montre: Settings → About → kliki 7 mrrat 3la **Build number**.
2. Settings → Developer options → che3el **ADB debugging**.
3. Telechargi `Sir.apk` mn: https://github.com/orinkashi/reelstop/releases/tag/sir-latest
4. Rkkeb l montre f l PC b l cable USB, w f l PC:
   ```
   adb devices
   adb install -r Sir.apk
   ```
   (F l montre ila tla3 "Allow USB debugging?" → OK.)

## Tla3 l kherja l Strava
```
adb pull /sdcard/Android/data/ma.sir.app/files/ .
```
Mn ba3d sir l **strava.com → Upload activity → File** w khtar l fichier `Sir_....gpx`.
