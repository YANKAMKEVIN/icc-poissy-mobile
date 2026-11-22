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
- **Mode Offline & Robustesse** : File d'attente (`ScanQueue`) pour les scans QR. Les scans échoués sur réseau instable sont mis en cache et rejoués automatiquement dès que la connexion revient.
- **Monitoring Live (Dashboard)** : Écran dédié (via Stats) avec design sombre, agrégation en temps réel des arrivées du jour, compteurs animés et jauges de remplissage par culte.
- **Affluence & Check-in** : 
    - Scan QR rapide.
    - Recherche et pointage manuel des membres.
    - Quick-add -12 ans avec **fenêtre d'annulation (Undo)** de 4 secondes avant envoi au serveur.
- **Sécurité** : Authentification biométrique (Empreinte / FaceID) avec fallback PIN/Schéma système pour sécuriser l''accès à la session.
- Navette passager (feed temps réel avec calcul de distance haversine), conducteur (émission GPS via pont de permission natif), supervision admin (santé de la flotte).
- UI adaptative : Navigation Material 3 standard sur Android et barre d'onglets **"Liquid Glass"** (UIKitView + Blur) sur iOS.
- Gestion des **deux formats d'erreur** (401 à plat vs enveloppé).

## TODO réalisés

1. ✅ **Scanner QR** — Android : CameraX + ML Kit (`QrScanner.android.kt`), avec permission caméra runtime, **testé sur device réel (preview live + analyse QR)**. iOS : AVFoundation + `AVCaptureMetadataOutput` via UIKitView (`QrScanner.ios.kt`, compile-vérifié).
2. ✅ **GPS conducteur** — Android : FusedLocationProvider en `callbackFlow` + pont de permission (`AndroidPermissions` câblé dans `MainActivity`). iOS : CLLocationManager + delegate (compile-vérifié).
3. ✅ **Connectivité** — `ConnectivityObserver` (`expect/actual`) pour piloter le rejeu de la `ScanQueue` et l'affichage de la bannière offline.
4. ✅ **Keychain iOS** — `TokenStorage.ios.kt` réécrit en Security framework (`kSecClassGenericPassword`, CoreFoundation), compile-verified.
5. ✅ **Icône de lanceur** — vector drawable `ic_launcher.xml` (glyphe navette), référencé au manifeste.

## Configuration locale (dev)

Le compte de test prérempli au login n'est **jamais** dans le code : il est lu, pour le flavor `dev` uniquement, depuis `local.properties` (non versionné) :

```properties
icc.dev.login=...
icc.dev.password=...
```

Sur iOS (build Debug), renseigner les variables d'environnement `ICC_DEV_LOGIN` / `ICC_DEV_PASSWORD` dans le schéma Xcode. Le flavor `prod` et les builds Release ne contiennent aucun identifiant.

## État (31/10/2026)

- Auth : refresh fiabilisé (tests `AuthRefreshTest`), logout serveur, couple neuf après changement de mot de passe, 429 gérés.
- Navette automatique (note back du 28/10) : le serveur détecte période et direction ; l'app n'envoie que gare + position + `accuracy`, affiche `parked` / `stopAt` / `atQuay`. Rendu passager testé (`PassengerDisplayTest`).
- En attente du back : points P1/P2 de `../DEMANDES-BACK.md` (idempotence des scans rejoués, `scannedAt`, `attendanceId`, `/list`, `/timeline`, monitoring du jour, compteurs) et arbitrage `block_jwts_on_revocation`.

## Onglet « Église » (22/11/2026)

Les rubriques du site qui n'ont pas encore d'API mobile s'ouvrent dans une WebView native (`core/platform/PlatformWebView` : `WebView` Android, `WKWebView` iOS), dans l'onglet **Église** (serviteurs : STAR, AIDE, ADMIN ; le site filtre ensuite les pages).
- Rubriques (`ui/church/ChurchSections.kt`) : Membres, Anniversaires, Statistiques membres, Nouveaux, Suivi, Statistiques des nouveaux, Familles de Disciples, Sans famille, Mes appels, Appels des responsables, À contacter, À encourager, Services, Mon profil complet.
- Connexion : sur la page de login du site, l'app demande l'empreinte / Face ID / code puis remplit et valide le formulaire avec le compte de l'app (« Connexion auto. » coché) — `ui/church/SiteAutofill.kt`. Le mot de passe est gardé chiffré (Keystore / Keychain, `CredentialStore`) à la connexion dans l'app, mis à jour au changement de mot de passe, effacé à la déconnexion. Une seule tentative : si le site refuse, l'utilisateur tape lui-même. Provisoire : à remplacer par un pont jeton → session web côté back. Cookies persistants, effacés à la déconnexion de l'app.
- Liens (`WebLinkPolicy`, testé) : `tel:` / `mailto:` / autres sites vers le système ; `/qr/scan` et `/navette/conducteur` basculent vers l'écran natif si l'utilisateur a l'onglet.
- Exports PDF : affichés par WKWebView sur iOS ; téléchargés via DownloadManager (avec cookies) sur Android.
- Le design du site est affiché tel quel (aucune injection CSS ; seul script : le remplissage du formulaire de login).
- Limites : pas encore de sélecteur de fichier (import de membres, photo de profil côté site) ; à remplacer rubrique par rubrique par des écrans natifs quand les API arriveront.

## Restant

- **Gestion affluence (link/delete)** — **bloqué côté API** : les méthodes repo existent, mais aucune route ne liste les présences avec leur `id`. **À remonter au back** : besoin d'un `GET /attendance/{serviceId}/list` renvoyant les présences + id pour alimenter l'UI de gestion.
- **Firebase/Crashlytics** volontairement non inclus (pas de `google-services.json`).
- Les impls natives iOS (QR/GPS/Keychain) sont **compile-vérifiées** mais pas exécutées sur device iOS (pas de Xcode ici) — à tester sur un Mac avec simulateur/device.
- **Navette en arrière-plan** : service au premier plan vérifié sur device Android ; le parcours complet conducteur (Démarrer → arrière-plan → positions reçues) reste à valider sur un serveur de test, le flavor dev pointant sur la prod.
- Avertissement Android « pages 16 Ko » sur les libs natives ML Kit/CameraX (informatif) : pour le release, viser des versions alignées 16 Ko.
