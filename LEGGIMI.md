# PeppeFly
App Android per DJI Mavic Mini. Ideazione: Giuseppe Madonia.

- Il codice sta in `app/src/main/java`; tutte le chiamate al kit DJI (Mobile SDK 4.18) sono in `KitDji.java` e `Chip.java`.
- La chiave DJI sta nei Secrets del progetto (`DJI_APP_KEY`) e non va mai scritta nel codice.
- Ramo `main`: ogni caricamento compila l'APK e lo pubblica nelle Releases. Ramo `lavoro`: compila e prova, senza pubblicare.
- Il kit DJI funziona solo su telefoni ARM: sull'emulatore si provano schermate e decodifica sicura.
