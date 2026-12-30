# Publier sur TestFlight

Le workflow **iOS TestFlight** construit l'app `fr.iccpoissy.app`, la signe et l'envoie sur App Store Connect. Il se lance à chaque fusion dans `main` qui touche l'app, et aussi à la main.

## À faire une fois

Le **titulaire** est le propriétaire du compte Apple Developer (ou un administrateur).

1. **Titulaire** : enregistrer l'identifiant `fr.iccpoissy.app` (Certificates, Identifiers & Profiles → Identifiers).
2. **Titulaire ou App Manager** : créer la fiche de l'app dans App Store Connect avec cet identifiant.
3. **Titulaire** : créer une clé API d'équipe, rôle App Manager (Utilisateurs et accès → Intégrations). Le fichier `.p8` ne se télécharge qu'une fois.
4. **Développeur** : sur son Mac, Trousseaux d'accès → Assistant de certification → Demander un certificat à une autorité de certification → enregistrer sur disque. Envoyer le fichier `.certSigningRequest` au titulaire.
5. **Titulaire** : créer un certificat **Apple Distribution** avec cette demande, puis un profil **App Store Connect** pour `fr.iccpoissy.app` avec ce certificat. Envoyer le `.cer` et le `.mobileprovision`.
6. **Développeur** : double-cliquer sur le `.cer`, puis dans Trousseaux d'accès exporter le certificat avec sa clé privée en `.p12`, avec un mot de passe.

## Les secrets GitHub

Dépôt → Settings → Secrets and variables → Actions. Ne jamais les coller ailleurs, le dépôt est public.

| Secret | Contenu |
|---|---|
| `APPLE_TEAM_ID` | identifiant de l'équipe (10 caractères, page Membership) |
| `ASC_KEY_ID` | Key ID de la clé API |
| `ASC_ISSUER_ID` | Issuer ID |
| `ASC_KEY_P8` | tout le contenu du fichier `.p8` |
| `IOS_CERT_P12_BASE64` | `base64 -i certificat.p12 \| pbcopy` |
| `IOS_CERT_PASSWORD` | mot de passe du `.p12` |
| `IOS_PROFILE_BASE64` | `base64 -i profil.mobileprovision \| pbcopy` |

## Publier une version

Rien à faire après une fusion. Pour relancer à la main : Actions → **iOS TestFlight** → Run workflow. Le numéro de build est celui de l'exécution. La version affichée (`MARKETING_VERSION`) se change dans `iosApp/Configuration/Config.xcconfig`.

Le groupe interne reçoit chaque build tout seul. Le workflow attend ensuite qu'Apple ait traité le build, l'ajoute au groupe externe **Église** et le propose à la validation d'Apple. La fiche « Test Information » (contact, compte de démonstration) doit être remplie pour que la validation parte ; sinon le workflow le signale par un avertissement. La question du chiffrement n'est plus posée : `Info.plist` déclare qu'aucun chiffrement non exempté n'est utilisé (à revoir si l'app en ajoute un).
