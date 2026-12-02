# QuietSnap 2.0 Alpha 3

Én APK med valg mellem bagkamera og frontkamera.

## Ændringer
- Tilføjet knappen **Tag testbillede nu**.
- Kameraet venter på mindst otte reelle preview-frames før stillbilledet.
- Autofokus forsøges før optagelsen; hvis driveren ikke understøtter det, fortsættes efter preview-opvarmning.
- Daglige alarmer bruger `AlarmManager.setAlarmClock()` og logger planlægning/modtagelse.
- Lageradgang efterspørges kun på Android 9; nyere versioner bruger appens kompatibilitetstilstand uden den gamle WRITE_EXTERNAL_STORAGE-tilladelse.
- Der bygges fortsat kun én APK med kameravalg.

## Bygning
Upload indholdet til GitHub-repositoryet, og kør GitHub Actions. Artefaktet hedder `QuietSnap-2.0-alpha3`.

## Test
1. Installer APK og giv tilladelser.
2. Vælg kamera og tidspunkter; tryk **Gem og aktivér**.
3. Tryk **Tag testbillede nu** og kontrollér `DCIM/QuietSnap`.
4. Test derefter begge automatiske tidspunkter.

## Vigtigt
Forsøgsbuild baseret på Camera1. Kildepakken er ikke bygget eller testet på OnePlus-enheder her. Nyere Android kan begrænse kameraadgang fra baggrunden. Meget mørke motiver kan være vanskelige at skelne fra kamerafejl.
