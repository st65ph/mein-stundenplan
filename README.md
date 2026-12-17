# Mein Stundenplan

Unabhängige Android-App für Indiware-kompatible VpMobil-Pläne. **Früher Entwicklungsstand**, nicht mit Indiware, VpMobil24 oder stundenplan24.de verbunden. Marken gehören ihren jeweiligen Eigentümern. Zugang nur mit den von der Schule bereitgestellten Zugangsdaten und unter Beachtung der Nutzungsbedingungen. Eine rechtliche Prüfung vor öffentlicher Verbreitung bleibt ratsam.

## Stand

Kotlin/Jetpack Compose, Android 8+. Mehrere Schulen, verschlüsselt gespeicherte Passwörter, datierter Abruf von Klassen-, Lehrer- und Raumplänen über stundenplan24.de, Tagesnavigation und Markierung der im XML gekennzeichneten Änderungen. Die Verfügbarkeit der Planarten hängt von Schule und Zugang ab. Der Zugriff und das XML-Format konnten noch nicht mit einem echten Schulzugang geprüft werden.

**Noch nicht umgesetzt:** separater Indiware-Direktserver/Download-Server-Zusatz, Fallback zwischen Servern, Favoriten, Wochenübersicht, Kursfilter, Offline-Caching, echte Push-Nachrichten bzw. Hintergrundbenachrichtigungen und automatische Updateprüfung. Die Update-Seite führt derzeit zu GitHub Releases. Bitte nicht als funktionsgleichen Ersatz für VpMobil24 betrachten.

## Bauen

Android Studio mit Android SDK 34 und JDK 17: Projekt öffnen oder `./gradlew assembleDebug` ausführen. Für einen Release-Build ohne Schlüssel wird lokal der Debug-Schlüssel verwendet und darf nicht als dauerhafter Produktionsschlüssel betrachtet werden.

## Verteilung

Der Workflow „Beta APK“ baut bei jedem Push auf `main` und aktualisiert das GitHub-Prerelease `beta`. „Offizielle Version“ wird unter Actions manuell gestartet, baut `main` und erstellt einen Release mit angegebenem Tag und Änderungen. Die Workflow-Dateien müssen dafür zuerst auf `main` liegen; die Beta startet erst nach einem Push dorthin. GitHub Pages kann in den Repository-Einstellungen auf `main` / `docs` gestellt werden. Solange das Repository privat ist, hängen Downloads und Pages von GitHub-Zugriffsrechten und Tarif ab.

Für installierbare Updates müssen alle Builds **denselben dauerhaften privaten Signaturschlüssel** verwenden und eine höhere Versionsnummer haben. Repository-Secrets `ANDROID_KEYSTORE_BASE64` (Base64 des Keystores), `ANDROID_STORE_PASSWORD`, `ANDROID_KEY_ALIAS` und `ANDROID_KEY_PASSWORD` einrichten. Den Schlüssel sicher außerhalb des Repos sichern; bei Verlust sind reguläre Updates nicht mehr möglich. Offizielle Releases verlangen diese Secrets. Ohne sie verwendet Beta einen kurzlebigen CI-Debug-Schlüssel: solche Betas sind nicht verlässlich übereinander oder über offizielle Versionen installierbar. `VERSION_CODE` verwendet Minuten seit 2020 (zwei Builds in derselben Minute erhalten dieselbe Nummer); bei bestehenden Installationen mit größerem Versionscode muss die Versionsstrategie angepasst werden.

APK aus GitHub Releases herunterladen, öffnen und gegebenenfalls Androids Installation aus dieser Quelle erlauben. Es gibt keine Play-Store-Verteilung.
