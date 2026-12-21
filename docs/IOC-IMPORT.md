# Signierter Offline-IOC-Import

## Zweck und Grenzen

Die Seite **Einstellungen → IOC-Import** übernimmt signierte Indikatoren für:

- Android-Paketnamen (`PAKET`),
- SHA-256-Fingerabdrücke von App-Signaturzertifikaten (`SIGNATUR_SHA256`, 64 Hex-Zeichen).

Treffer werden als eigene Befunde in der vorhandenen App-Prüfung gespeichert und bei neuen Befunden gemeldet. Die festen Tracker-Signaturen, Vigil-Richtlinien, Soll-Werte, Ausnahmen und sonstigen Einstellungen werden nicht importiert oder verändert. Wie bei den bisherigen App-Befunden bleiben System-Apps, Vigil selbst und vertraute Apps von Ereignismeldungen ausgenommen.

Der Import ist kein Kanal für Domains, IP-Adressen, Dateihashes oder beliebige Konfiguration. Eine unlesbare oder abgelaufene importierte Liste wird in der App-Prüfung als Ausfall sichtbar; sie wird nicht still weiterverwendet.

## Vertrauensmodell

Der gerätegebundene Protokoll-/Export-Schlüssel und der APK-Release-Fingerabdruck sind **keine** Vertrauenswurzel für IOC-Dateien. Stattdessen hinterlegt der Nutzer einen separaten öffentlichen ECDSA-P-256-Schlüssel mit frischer PIN. Nur die Base64-kodierte X.509-`SubjectPublicKeyInfo` wird eingelesen; der private Schlüssel bleibt außerhalb der App.

Ein Schlüsselwechsel leert die bisherige IOC-Liste und setzt die Seriennummer auf 0. Der SHA-256-Fingerabdruck des öffentlichen Schlüssels wird vor der PIN-Bestätigung und danach in der Seite angezeigt.

Jede Datei muss:

- das Format `vigil-ioc/1` verwenden,
- mit dem hinterlegten Schlüssel gültig signiert sein (`SHA256withECDSA`),
- eine strikt höhere Seriennummer als die aktuelle Liste haben,
- zum Prüfzeitpunkt noch gültig sein,
- höchstens 1 MiB groß sein und höchstens 5.000 eindeutige, gültige Indikatoren enthalten.

Die Signatur wird vor der PIN-Auswahl geprüft und beim Import nach der frischen PIN erneut geprüft. Erst dann ersetzt eine atomare Datei den bisherigen Bestand. Eine signierte leere Liste mit neuer Seriennummer entfernt alle bisherigen Indikatoren.

## Dateiformat

Die signierte Eingabe ist die UTF-8-JSON-Nutzlast **ohne** das Feld `signatur`, in genau dieser Feldreihenfolge und ohne zusätzliche Leerzeichen:

```json
{"format":"vigil-ioc/1","serie":3,"gueltigBisWandMs":2000000000000,"indikatoren":[{"art":"PAKET","wert":"org.example.app","beschreibung":"Test"}]}
```

Die Datei enthält dieselben Felder und zusätzlich `signatur` am Ende; deren Wert ist die Base64-kodierte ECDSA-Signatur über die obigen Bytes. `beschreibung` ist auch bei leerem Text vorhanden. Das mitgelieferte Werkzeug ist die Referenz für die kanonische Form.

## Schlüssel und Dateien offline erzeugen

Voraussetzung ist ein JDK mit Source-Launcher (im Projekt JDK 25). Alle folgenden Aufrufe erfolgen lokal; es gibt keinen Netzwerkzugriff.

```sh
mkdir -p ~/.vigil-ioc
chmod 700 ~/.vigil-ioc

java tools/IocSignieren.java keygen \
  ~/.vigil-ioc/privat.key ~/.vigil-ioc/oeffentlich.key
```

`keygen` überschreibt keine vorhandene Datei. Die private PKCS#8-Datei wird mit Modus `600` angelegt und nie ausgegeben. Das Werkzeug gibt den öffentlichen Schlüssel und seinen hexadezimalen SHA-256-Fingerabdruck aus.

Eine Liste signieren (Beispiel: 30 Tage gültig, GNU `date`):

```sh
ABLAUF=$(date -d '+30 days' +%s%3N)

java tools/IocSignieren.java sign \
  ~/.vigil-ioc/privat.key ~/.vigil-ioc/oeffentlich.key \
  1 "$ABLAUF" ~/.vigil-ioc/ioc-serie-1.json \
  'paket:org.example.app=Beispielpaket' \
  'signatur:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef=Beispielzertifikat'
```

Pro Indikator ist genau eine der Formen erlaubt:

```text
paket:android.package.name=Optionaler Text
signatur:64-hex-zeichen=Optionaler Text
```

Ohne Indikatorargumente entsteht eine signierte leere Liste. `sign` prüft das Schlüsselpaar und die erzeugte Signatur vor dem Schreiben. Vorhandene Ausgabedateien werden nicht überschrieben. Den Fingerabdruck später erneut anzeigen:

```sh
java tools/IocSignieren.java fingerprint ~/.vigil-ioc/oeffentlich.key
```

## In Vigil importieren

1. Unter **Einstellungen → IOC-Import** den gesamten öffentlichen Base64-Schlüssel einfügen.
2. **Schlüssel prüfen** wählen und den angezeigten Fingerabdruck unabhängig vergleichen.
3. **Schlüssel mit PIN vertrauen** wählen.
4. Die signierte JSON-Datei wählen und Signatur, Seriennummer, Indikatorzahl und Ablaufdatum prüfen.
5. **Liste mit PIN importieren** wählen. Vigil validiert dieselbe Datei erneut und stößt danach die App-Prüfung an.

Die private Schlüsseldatei gehört nicht auf dasselbe unverschlüsselte Medium wie die auszuliefernden IOC-Dateien und nicht ins Repository.
