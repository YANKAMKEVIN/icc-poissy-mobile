# Publication Android : test interne Google Play

Identifiant de l'appli : `fr.iccpoissy.app` (définitif : Google Play ne permet plus de le changer après le premier envoi).

## Ce que fait la CI (`.github/workflows/google-play.yml`)

- **Pull request** : construit le bundle de publication et vérifie les pages de 16 Ko. Rien n'est envoyé.
- **Fusion dans `main`** : construit le bundle signé et l'envoie sur la piste de test interne, si la variable `PLAY_UPLOAD` vaut `true`.
- **Numéro de version** : `versionCode = 100 + numéro d'exécution du workflow`, il monte tout seul. Le nom de version (`1.0`) se change avec `-PiccVersionName=` ou dans `androidApp/build.gradle.kts`.

## À poser une fois dans GitHub (Settings, Secrets and variables, Actions)

Secrets :

| Nom | Contenu |
|---|---|
| `ICC_UPLOAD_KEYSTORE_BASE64` | le fichier de clé d'envoi (.jks), encodé en base64 |
| `ICC_UPLOAD_KEYSTORE_PASSWORD` | mot de passe du fichier |
| `ICC_UPLOAD_KEY_ALIAS` | alias de la clé |
| `ICC_UPLOAD_KEY_PASSWORD` | mot de passe de la clé |
| `PLAY_SERVICE_ACCOUNT_JSON` | le JSON du compte de service qui a le droit d'envoyer sur la Play Console |

Variables :

| Nom | Valeur |
|---|---|
| `PLAY_UPLOAD` | `true` pour autoriser l'envoi depuis `main` |
| `PLAY_RELEASE_STATUS` | `draft` tant que l'appli n'a jamais été publiée sur une piste, puis `completed` |

## Premier envoi

1. Créer l'appli dans la Play Console avec l'identifiant `fr.iccpoissy.app`, et activer la signature par Google Play.
2. Donner au compte de service l'accès à cette appli (Utilisateurs et autorisations).
3. Poser les secrets et les variables ci-dessus, puis fusionner dans `main` (ou relancer le workflow sur `main`).
4. Dans la Play Console, piste « Test interne » : valider la release en brouillon, ajouter les adresses Gmail des testeurs, et leur envoyer le lien d'inscription.
5. Passer `PLAY_RELEASE_STATUS` à `completed` : les envois suivants arrivent chez les testeurs sans action.

## Build local

```bash
./gradlew :androidApp:bundleProdRelease            # non signé
ICC_KEYSTORE_FILE=… ICC_KEYSTORE_PASSWORD=… ICC_KEY_ALIAS=… ICC_KEY_PASSWORD=… \
  ./gradlew :androidApp:bundleProdRelease -PiccVersionCode=123
tools/check_16k.sh androidApp/build/outputs/bundle/prodRelease/androidApp-prod-release.aab
```
