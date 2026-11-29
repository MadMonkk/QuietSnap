# QuietSnap 2.0 alpha 2 – én APK med kameravalg

Dette projekt bygger én APK via GitHub Actions, så du ikke behøver Android Studio på din egen computer.

**QuietSnap 2.0-alpha1:** Denne testversion forsøger op til tre kameraoptagelser, frigiver kameraet mellem forsøg, har timeout og afviser kun JPEG-billeder, der er ugyldige eller næsten ensartet helt sorte. Afviste billeder gemmes ikke. Den bruger fortsat Camera1 for at bevare kompatibilitet med OnePlus 3T/Android 9.

## Én APK med kameravalg
QuietSnap bygger nu kun én APK. I appen kan du selv vælge bagkamera eller frontkamera. Appen kan planlægge ét eller to billeder om dagen, gemmer JPEG-billeder lokalt i `DCIM/QuietSnap` og forsøger at genskabe tidsplanen efter genstart.

## Byg APK-filer uden Android Studio
1. Log ind på GitHub og opret et nyt repository, fx `QuietSnap`.
2. Pak denne ZIP-fil ud på din computer.
3. Upload indholdet af mappen `QuietSnap` til roden af repository'et. Sørg for, at `.github/workflows/build-apk.yml` også uploades.
4. Gå til fanen **Actions** i repository'et. Hvis GitHub beder om det, skal du aktivere workflows.
5. Vælg **Build QuietSnap APK** og tryk **Run workflow**. En push til `main` eller `master` starter også bygningen automatisk.
6. Vent, til jobbet bliver grønt. Åbn kørslen, og find **Artifacts** nederst.
7. Hent artefaktet `QuietSnap-2.0-alpha2`. Det indeholder én APK: `QuietSnap_2.0-alpha2.apk`.
8. Overfør den ønskede APK til telefonen, åbn den og tillad installation fra den app, du bruger til at åbne filen.

## Første opsætning på telefonen
1. Åbn appen og giv kamera- og lageradgang.
2. Vælg et eller to tidspunkter og tryk **Gem og aktivér**. Vælg bagkamera eller frontkamera i appen.
3. I telefonens batteriindstillinger skal QuietSnap så vidt muligt undtages fra batterioptimering. OxygenOS kan have yderligere baggrundsbegrænsninger.
4. Test først med et tidspunkt få minutter fremme, mens telefonen er låst og skærmen slukket.

## Vigtigt
Dette projekt er ikke testet på en fysisk OnePlus 3T. Android/OxygenOS kan begrænse kameraadgang fra baggrundstjenester; derfor er der ingen garanti for, at fotografering i standby virker konsekvent før praktisk test. Appen viser en vedvarende notifikation under fotograferingen. Projektet bruger fortsat target SDK 28 for at bevare den eksisterende baggrundsadfærd under den første stabilitetstest. Det kan installeres på nyere Android-versioner, men er endnu ikke en moderne Play Store-målversion, og kameraadgang i baggrunden kan være blokeret af nyere Android-versioner eller producentens strømstyring.

GitHub Actions bygger debug-APK'er. De er beregnet til installation og test, ikke som signeret produktionsudgivelse.

## Fejlretning: sorte billeder
Denne udgave vælger en JPEG-størrelse, som kameraet faktisk understøtter, venter kort efter opstart og angiver automatisk eksponering, hvidbalance og fokus i stillbilledanmodningen. Det er en forbedring, ikke en garanti; test på den konkrete OnePlus 3T.


## Alternativ kameratest (Camera1)
Denne testudgave bruger Androids ældre Camera1-API i stedet for Camera2 og starter en skjult preview-surface før billedet tages. Det kan hjælpe på enheder, hvor Camera2-implementeringen giver sorte billeder. Det er stadig en testudgave og ikke bekræftet på en fysisk OnePlus 3T. Hvis billedet fortsat er sort, bør vi indsamle en fejl-log fra telefonen frem for at gætte på flere ændringer.


## Ændringer i 2.0-alpha1
- Op til tre forsøg ved kamera-/JPEG-fejl.
- Kamera og SurfaceTexture frigives mellem forsøg.
- Timeout, så tjenesten ikke hænger uendeligt ved manglende kameracallback.
- JPEG afkodes i lav opløsning og kontrolleres for næsten ensartet sort indhold.
- Næsten sorte/ugyldige billeder gemmes ikke; fejl logges under tagget `QuietSnap`.
- Vedvarende notifikation under optagelsen og 90 sekunders wake lock.

**Vigtigt:** Dette er en første alpha og ikke fysisk testet. Sort-billedkontrollen er bevidst konservativ; den kan ikke garantere, at alle kamerafejl opdages, og meget mørke motiver kan stadig give mørke billeder. På Android 10–16 skal baggrundsoptagelse testes særskilt på den konkrete telefon. Androids nyere baggrunds- og kamera-regler betyder, at helt ubemærket optagelse fra en alarm ikke kan garanteres på alle modeller.


## Ændringer i 2.0-alpha2
- Samlet til én APK med kameravalg.
- Beholder package-id `dk.quietsnap.valg`, så den kan opdatere den tidligere Kameravalg-udgave uden først at afinstallere den.
- GitHub Actions bygger og uploader kun `QuietSnap_2.0-alpha2.apk`.
