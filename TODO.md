# TODO – ausgewählte Vigil-Erweiterungen

- Stand: 21.12.2026
- Arbeitsstand: **PR #117**, Branch `vibe/first-12-features-7152e5`, gegen `main`; PR ist ein offener Draft und **nicht gemergt**.

Diese Datei ist der persistente Arbeitsplan für die 26 vom Nutzer ausgewählten Nummern aus der Liste „50 Erweiterungsvorschläge“. Sie ist bei Kontextverlust oder Komprimierung zuerst zu lesen. Für diese Nummern gelten diese Datei und PR #117 vor älteren Einträgen in `features.md` oder `docs/STAND.md`.

## Verbindlicher Status

### In PR #117 implementiert und gepusht

Die folgenden zwölf Pakete sind gemäß Nutzerangabe und PR-Beschreibung implementiert und gepusht. Der PR weist für sie einen erfolgreichen Lauf von `./gradlew pruefeModulgraph spotlessCheck testDebugUnitTest detekt` aus; dieser Lauf wurde in der aktuellen Sitzung nicht erneut ausgeführt. **Implementiert und gepusht bedeutet nicht gemergt.**

| Nr. | Umfang gemäß PR #117 | Aufwand | Offener Rest |
|---|---|---|---|
| 1 | Globale Suche über Seiten, Richtlinien, Apps, Wächter und Protokoll | M | Review/Merge des PR |
| 2 | Zentraler Ausnahmen- und Vertrauenscenter | M | Review/Merge des PR |
| 6 | Zeitgesteuerte Verschärfung mit persistenten Fristen | M | Review/Merge des PR |
| 9 | App-Sprache auswählen, Deutsch/Englisch | M | Review/Merge des PR |
| 7 | Recovery-Drill ohne Verbrauch begrenzter Codes | M | Review/Merge des PR |
| 11 | APK-Rechte und Komponenten vor der Installation prüfen | M | Review/Merge des PR |
| 12 | Update-Diff für Rechte und Komponenten | M | Review/Merge des PR |
| 13 | Gefährliche Rechtekombinationen erkennen | M | Review/Merge des PR |
| 14 | Signierter Offline-IOC-Import inklusive P256- und Lokalisierungs-Fixes | L | Review/Merge des PR |
| 16 | Befristete App-Freigaben und App-Vertrauen | M | Review/Merge des PR |
| 19 | Mobilfunkregeln dauerhaft oder an „Unterwegs“ binden | M | Review/Merge des PR |
| 20 | Profile und Profilsperren überwachen | M | **Emulatortest offen**, danach Review/Merge |

### Grenzen der erledigten Pakete

Der Umfang im PR ist maßgebend und teilweise enger als der ursprüngliche Langtext. Diese Grenzen nicht durch stillschweigende Erweiterung verändern:

- **#14:** Importiert werden nur `PAKET` und `SIGNATUR_SHA256`. Domains, IP-Adressen, Dateihashes und beliebige Konfiguration sind ausdrücklich ausgeschlossen; siehe `docs/IOC-IMPORT.md`. Ein späterer Domain-Abgleich bedarf eines eigenen Auftrags.
- **#16:** Befristbar sind App-Freigabe und App-Vertrauen. Rechte, Mobilfunk und Browser sind laut `features.md` nicht befristbar.
- **#19:** Umgesetzt ist die Bindung an den Zusatz „Unterwegs“, nicht jede denkbare lageabhängige Netzregel aus dem ursprünglichen Langtext.
- **#20:** Öffentliche Android-APIs erlauben keine zuverlässige Klon-/Private-Space-Unterscheidung fremder Profile. Keine Hidden APIs und keine Profilnamen; der Emulatortest fehlt noch.

### Unmittelbar offene Abschlussarbeiten

- [ ] **#20 – Emulatortest nachholen:** Profilwechsel, Entfernungen und Profilsperren am Emulator prüfen; Ergebnis und Grenzen in PR #117 sowie `features.md` dokumentieren. Unit- und Robolectric-Tests sind laut PR bereits grün.
- [ ] **PR #117 – Review, Checks und Merge:** Draft-Status, CI-Ergebnisse und die oben genannten Umfangsgrenzen prüfen. Erst nach dem Merge ist der Stand in `main` angekommen.

## Noch nicht abgearbeitet

Die folgenden 14 Pakete sind weder im PR #117 enthalten noch als erledigt bestätigt. Aufwandswerte stammen unverändert aus der Vorlage und sind nur grobe S/M/L-Schätzungen.

### #21 – VPN-/Proxy-Wächter (M)

- [ ] Neues aktives VPN, Always-on-VPN und Proxyänderungen melden, ohne Verkehrs- oder Zielinhalte auszuwerten.
- **Bestand:** VPN-Konfiguration kann bereits gesperrt werden; Always-on-VPN-Lockdown aus Vorschlag #18 ist nicht Bestandteil dieser Liste.
- **Zuerst:** Android-API und Sichtgrenzen hinter VPN prüfen; read-only Wächter von einer durchsetzenden VPN-Richtlinie trennen.

### #22 – SIM-/eSIM-Abo-Wächter (M)

- [ ] Neues, entferntes oder aktiviertes Abo je Slot erkennen; keine Rufnummer, IMEI oder ICCID speichern.
- **Bestand:** `Rufumleitungswache` nutzt bereits `OnSubscriptionsChangedListener`; neue/inaktive Abos und SIM-Entnahme werden in anderen Wächtern teilweise behandelt.
- **Zuerst:** Lückenanalyse gegen Rufumleitung und SIM-Notschalter, damit keine Doppelmeldungen oder widersprüchlichen Grundlinien entstehen.

### #23 – Mobilfunk-Herabstufungs-Wächter (M)

- [ ] Wechsel etwa von 5G/4G auf 3G/2G und unerwartetes Roaming melden; keine Funkzellen oder Standortdaten speichern.
- **Bestand:** Eine 2G-Sperre und SIM-/Netzwächter existieren; ein Wächter für Mobilfunkgenerationen und Roaming ist nicht belegt.
- **Zuerst:** Öffentliche API und OEM-Unterstützung prüfen; nicht aus Symbolen oder nicht belegten Hidden APIs ableiten.

### #24 – Sensorwächter bei ausgeschaltetem Display (L)

- [ ] Kamera-, Mikrofon- und optionale Standortzugriffe auch bei ausgeschaltetem Display ohne Gerätesperre erkennen; nur Metadaten, keine Inhalte oder Koordinaten.
- **Bestand:** Kamera/Mikrofon bei Sperre einschließlich Bildschirm aus ist vorhanden. Die Standortnutzung des WLAN-Wächters ist kein allgemeiner Standortzugriffs-Wächter.
- **Entscheidung:** Optionalität, benötigte Rechte und Hintergrundzugriff vor Umsetzung festlegen; keine Koordinaten oder Standortverläufe speichern.

### #25 – USB-Geräteklassen-Wächter (M)

- [ ] Neue HID-, Speicher- oder Netzwerkgeräte unterscheiden; neue Tastaturen bei Sperre als mögliches BadUSB-Signal behandeln.
- **Bestand:** USB-Geräte/-Zubehör, vertrautes AOA und Datenträger werden bereits gelesen.
- **Zuerst:** Verfügbare Geräteklassen, Android-APIs und Hardwaretests festlegen; nur notwendige Deskriptoren/Merkmale speichern und mit #2 verzahnen.

### #26 – Nahfeld-Wächter (M)

- [ ] Unerwartete NFC-, Wi-Fi-Direct- oder UWB-Aktivierung bei Sperre melden, ohne Tag-Inhalte oder Nutzdaten zu lesen.
- **Bestand:** `nearfield_radio_disabled` kann diese Funkarten einschränken; ein Aktivierungswächter ist nicht belegt.
- **Zuerst:** Broadcasts/APIs je Android-Version und OEM prüfen; Sperren und Melden getrennt behandeln.

### #27 – WLAN-Privacy-Wächter (M)

- [ ] Deaktivierte MAC-Randomisierung und Herabstufungen gespeicherter Netze erkennen; nur Prüfwerte statt Adressen speichern.
- **Bestand:** `WlanLeser` und `WlanBewerter` kennen `festeMac` bereits; Sicherheitsherabstufungen werden teilweise behandelt.
- **Zuerst:** Fehlende Übergänge und Verlaufslogik gegen den Ist-Code prüfen. Niemals MAC, BSSID oder SSID neu im Klartext protokollieren.

### #28 – Reinstall- und Signatur-Wächter (M)

- [ ] Deinstallation/Neuinstallation desselben Pakets sowie Signatur- und Installerwechsel erkennen und Zero Trust erneut anwenden.
- **Bestand:** Signaturdigest bindet Vertrauen/Freigaben; Installer-Herkunft und die Neufestlegung von Mobilfunkregeln nach Neuinstallation existieren.
- **Zuerst:** Fehlende Ereignisse und Überschneidungen mit App-Prüfung, Eingriffswerkzeugen und Installer-Wächter abgrenzen.

### #29 – Tapjacking-Erkennung (M)

- [ ] Verdeckte oder blockierte Berührungen auf PIN-, Recovery- und kritischen Bestätigungsdialogen protokollieren und optional melden.
- **Bestand:** Am PR-Stand ist `HIDE_OVERLAY_WINDOWS` vorhanden; `filterTouchesWhenObscured` und `onFilterTouchEventForSecurity` sind nicht vorhanden. `bericht.md` führt S-06.
- **Entscheidung:** Protokollierungs- und Fail-closed-Verhalten festlegen; keine Touchkoordinaten, PIN-Eingaben oder Bildschirminhalte speichern.

### #30 – Ereignis-Korrelation zu Angriffsketten (L)

- [ ] Vorhandene Signale zu verständlichen Angriffsketten kombinieren, etwa neue Bedienungshilfe + Overlay + Netzverkehr bei Sperre.
- **Bestand:** #13 liefert im PR #117 erste Rechtekombinationen; die übrigen Signale sind teilweise noch offen.
- **Abhängigkeiten:** Nach den benötigten Einzelwächtern #21–#29 aufsetzen. Regeln, Zeitfenster, Erklärungen und False-Positive-Tests vor Reaktionen festlegen; zunächst nur melden.

### #31 – Zentrales Grundlinien-Center (M)

- [ ] Lernfortschritt je Wächter zeigen, „noch nicht geschützt“ klar kennzeichnen und Grundlinien nach legitimen Änderungen geführt zurücksetzen.
- **Bestand:** Einzelne Wächter haben Grundlinien/Lernphasen; #2 schafft im PR #117 einen zentralen Ausnahmen- und Vertrauensbereich.
- **Zuerst:** Gemeinsames Statusmodell entwerfen; Rücksetzungen nur mit Diff und PIN, niemals stillschweigend Schutz verringern.

### #32 – Update- und PIN-geschützter Wartungsmodus (L)

- [ ] Automatisch endendes Fenster für erwartbare OS-, App- und Bootänderungen; anschließend vollständiger Diff.
- **Bestand:** #6 und #16 liefern im PR #117 Fristen und befristete Ausnahmen; Update- und Patchstandsfunktionen existieren.
- **Entscheidung:** Fail-open gegen Fail-closed, zulässige Änderungen und automatische Beendigung vorab festlegen. Vorher-/Nachher-Diff, PIN und vollständige Rücknahme sind Pflicht.

### #40 – Anomalieerkennung bei Entsperrungen (M)

- [ ] Ungewöhnliche Zeiten oder Abläufe aus der vorhandenen Entsperr-Chronik erkennen.
- **Bestand:** Die Chronik speichert Zeitpunkt, Art und Methode lokal für höchstens 30 Tage/3.000 Einträge, nicht im Export/Backup.
- **Datenschutz:** Keine biometrischen Merkmale oder Templates. Prüfen, ob die vorhandene Methodenangabe „Biometrie“ unter die neue Vorgabe fällt und sie gegebenenfalls entfernen; Fehlalarme und lokale Auswertungsgrenzen testen.

### #44 – Granulares Datenschutz-Center (M)

- [ ] Je Datenart Zweck, Speicherort, Dauer und Exportumfang zeigen; abgeleitete Daten wie die Entsperr-Chronik getrennt mit PIN löschbar machen.
- **Bestand:** `PRIVACY.md` dokumentiert Datenarten bereits. Die Nichtlöschung der Entsperr-Chronik ist in `docs/changelog-teile/auswerter.md` und `docs/changelog-teile/ENTSCHEIDUNGEN.md` als offener Punkt notiert.
- **Entscheidung:** Löschsemantik für abgeleitete Speicher und die append-only Protokollkette getrennt festlegen. Löschungen als nachvollziehbares Ereignis behandeln, ohne signierte Historie nachträglich zu verändern.

## Übliche Definition of Done für jeden neuen Punkt

1. **Bestand und Umfang zuerst klären:** vorhandene Bausteine, Android-API/OEM-Grenzen, Direct Boot, Neustart/Doze, Migration sowie Fail-open/Fail-closed dokumentieren. Keine stille Erweiterung über den jeweiligen Auftrag hinaus.
2. **Architektur und Datenschutz wahren:** Modulgrenzen und den vorhandenen Änderungspfad verwenden; Abschwächungen mit Diff und PIN. Keine Cloud-Konsole, keine Fleet-Fernsteuerung und keine neuen Netzaufrufe oder Rechte ohne ausdrückliche Entscheidung. Sensible Werte minimieren und nur als Prüfwerte speichern; niemals PINs, Wiederherstellungscodes oder private Schlüssel ins Repository oder in Logs schreiben.
3. **Tests:** passende Unit-, Property-, Architektur-, Robolectric-/Compose- und Negativtests ergänzen; Migration und Regression abdecken. Hardware-/OEM-Fälle am Emulator oder auf einem echten Gerät prüfen, soweit verfügbar; nicht prüfbare Fälle ausdrücklich als offen ausweisen.
4. **Lokalisierung und Bedienung:** deutsche und englische Texte, Pluralformen, große Schrift/Barrierefreiheit und direkte Routen prüfen. Persistierte Alttexte und Originalbelege nicht durch Übersetzung verfälschen.
5. **Doku nachziehen:** diesen TODO-Status, `CHANGELOG.md` und bei Verhaltens-, Rechte- oder Datenänderungen auch `README.md`, `PRIVACY.md`, `features.md` sowie Entscheidungen/Konzept aktualisieren. Offene Gerätetests nicht als grün darstellen.
6. **Verifikation:** vor Commit/Release `tools/pruefen.sh` unter dem Build-Lock ausführen, niemals parallele Gradle-Builds. Zusätzlich läuft der aktuelle Workflow `.github/workflows/ci-cd.yml`; ältere „kein CI“-Notizen sind historisch. Ein Häkchen erst nach Umsetzung, erforderlichen Tests und Doku setzen.

## Nicht Bestandteil dieser Arbeitsliste

Ohne neuen ausdrücklichen Auftrag nicht aufnehmen: Remote-Wipe/Duress-PIN, versteckte Apps, frei konfigurierbare Profile, Härtungs-Score, Fleet-/Cloud-Fernsteuerung sowie die nicht ausgewählten Nummern der ursprünglichen 50er-Liste. Insbesondere #18 Always-on-VPN-Lockdown ist nicht mit #21 verwechseln.
