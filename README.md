# NutriSearch — app Android

Versione Android nativa (Kotlin + Jetpack Compose) della webapp NutriSearch.

**APK da installare:** [`release/NutriSearch.apk`](release/NutriSearch.apk)

## Sezioni
- **Diario** – scegli il pasto, cerca l'alimento, inserisci la quantità e aggiungilo.
  Il diario si costruisce da solo, diviso per pasto, nel formato da copiare in ChatGPT.
  Restano le note personali.
- **Acqua** – contatore con obiettivo modificabile e cronologia.
- **Storico** – "Salva e chiudi giornata", schede copiabili.
- **Alimenti** (al posto del gioco) – aggiungi o modifica un alimento con un campo per ogni valore:
  calorie, proteine, carboidrati (zuccheri), grassi (saturi), fibre, sale, note;
  i valori si riferiscono a 100 g, 100 ml o 1 pezzo.

I dati restano nello stesso database Firebase della webapp: alimenti, diario e storico
sono gli stessi e il sito continua a funzionare.

## Compilare
```
./gradlew assembleRelease     # -> app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest   # test + screenshot (-Proborazzi.test.record=true)
```

La chiave di firma (`app/nutrisearch-release.jks`) non è nel repository: va copiata lì prima di compilare
una versione da installare sopra quella esistente. Senza chiave si compila comunque, con la firma di debug.
