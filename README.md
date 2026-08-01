# ICC Poissy — App mobile (KMP)

Application des serviteurs ICC Poissy en **Kotlin Multiplatform + Compose Multiplatform** (UI 100 % partagée iOS + Android). Construite à partir du contrat `../api-doc.yaml`.

## État de la vérification

| Cible | Statut |
|---|---|
| `:shared:compileCommonMainKotlinMetadata` | ✅ compile |
| `:androidApp:assembleDebug` (APK) | ✅ build (`androidApp-debug.apk`) |
| `:shared:testAndroidHostTest` | ✅ 12/12 tests verts |
| `:shared:compileKotlinIosSimulatorArm64` | ✅ compile |

```bash
./gradlew :androidApp:assembleDebug        # APK Android
./gradlew :shared:testAndroidHostTest      # tests communs
./gradlew :shared:compileKotlinIosSimulatorArm64
```

## Lancer sur iOS

Le projet Xcode est dans `iosApp/iosApp.xcodeproj` (framework Kotlin embarqué automatiquement via la build phase `embedAndSignAppleFrameworkForXcode`). Vérifié : build simulateur `** BUILD SUCCEEDED **`.

### Simulateur (aucune signature requise)
```bash
open iosApp/iosApp.xcodeproj    # puis choisir un simulateur iPhone et Cmd+R
```

### Device physique (nécessite un compte Apple)
La signature est la seule étape manuelle — elle demande votre compte Apple, à faire dans Xcode :
1. `open iosApp/iosApp.xcodeproj`
2. Cible **iosApp** → onglet **Signing & Capabilities** → cocher **Automatically manage signing** → choisir votre **Team** (un compte Apple gratuit suffit pour un device perso, certificat valable 7 jours). Cela renseigne `TEAM_ID`/`DEVELOPMENT_TEAM` (sinon éditer `iosApp/Configuration/Config.xcconfig`).
3. Brancher l'iPhone/iPad en USB, le déverrouiller, **faire confiance** à l'ordinateur.
4. Choisir le device dans la barre de destination → **Cmd+R**.
5. Au 1er lancement, sur l'appareil : **Réglages → Général → VPN et gestion de l'appareil → faire confiance** au certificat développeur.

Les autorisations caméra (scan QR) et localisation (mode conducteur) sont déjà déclarées dans `iosApp/iosApp/Info.plist` (`NSCameraUsageDescription`, `NSLocationWhenInUseUsageDescription`).

> Note : les impls natives iOS (QR/GPS/Keychain) sont compile-vérifiées mais pas encore exécutées sur device — c'est ce run qui les validera.

## Architecture

`shared/src/commonMain/kotlin/com/kevin/icc/`
- `core/` — config d'API (prod/dev), session (SessionStore + TokenStorage chiffré), logging, plateforme (QR, GPS en `expect/actual`).
- `data/` — `api/` (client Ktor + Auth bearer/refresh, data source typé, parseur d'erreur double format), `repository/` (Auth, Navette, Attendance), `offline/` (file d'attente des scans).
- `domain/model/` — modèles sérialisables mappés sur `api-doc.yaml`.
- `ui/` — thème, navigation par capabilities, écrans + ViewModels par feature (auth, navette passager/conducteur/admin, affluence services/check-in/monitoring).
- `di/AppModule.kt` — Koin.

## Ce qui est câblé de bout en bout

- Auth login → `/me` → session chiffrée persistée ; refresh **rotatif** via le plugin Ktor Auth ; session silencieuse au démarrage.
- Navigation **pilotée par les capabilities** (onglets Navette / Conduire / Supervision / Affluence).
- Navette passager (feed temps réel, parsing tolérant du shape inactif `{"active":false}`), conducteur (émission GPS + start/stop), supervision admin (diagnostic santé).
- Affluence : sélection culte, check-in scan/manuel/invité/enfant, file offline des scans, monitoring live.
- Gestion des **deux formats d'erreur** (401 à plat vs enveloppé).

## TODO réalisés

1. ✅ **Scanner QR** — Android : CameraX + ML Kit (`QrScanner.android.kt`), avec permission caméra runtime, **testé sur device réel (preview live + analyse QR)**. iOS : AVFoundation + `AVCaptureMetadataOutput` via UIKitView (`QrScanner.ios.kt`, compile-vérifié).
2. ✅ **GPS conducteur** — Android : FusedLocationProvider en `callbackFlow` + pont de permission (`AndroidPermissions` câblé dans `MainActivity`). iOS : CLLocationManager + delegate (compile-vérifié).
3. ✅ **Keychain iOS** — `TokenStorage.ios.kt` réécrit en Security framework (`kSecClassGenericPassword`, CoreFoundation), compile-vérifié.
4. ✅ **Icône de lanceur** — vector drawable `ic_launcher.xml` (glyphe navette), référencé au manifeste.

## Restant

- **Gestion affluence (link/delete)** — **bloqué côté API** : les méthodes repo existent, mais aucune route ne liste les présences avec leur `id`. **À remonter au back** : besoin d'un `GET /attendance/{serviceId}/list` renvoyant les présences + id pour alimenter l'UI de gestion.
- **Firebase/Crashlytics** volontairement non inclus (pas de `google-services.json`).
- Les impls natives iOS (QR/GPS/Keychain) sont **compile-vérifiées** mais pas exécutées sur device iOS (pas de Xcode ici) — à tester sur un Mac avec simulateur/device.
- Avertissement Android « pages 16 Ko » sur les libs natives ML Kit/CameraX (informatif) : pour le release, viser des versions alignées 16 Ko.
