# PepsHome

<img src="artwork/pepshome.png" alt="Icône de PepsHome" width="104">

PepsHome accompagne un déménagement lorsque les périodes d’occupation de deux logements se chevauchent. Depuis **Mes logements**, ajoutez le logement de départ et celui d’arrivée, puis sélectionnez celui dont vous souhaitez gérer le planning.

* Enregistrer, renommer et supprimer plusieurs logements.
* Définir, modifier ou retirer la date civile de fin de contrat de chaque logement.
* Planifier plusieurs états des lieux de sortie avec une date, une heure, des notes et le fuseau du logement. Les rendez-vous apparaissent par ordre chronologique.
* Sur Android en mode local, demander un rappel environ une heure avant le rendez-vous. WorkManager tient compte des modifications et contrôle que le rendez-vous existe toujours. L’heure de remise dépend des restrictions d’énergie Android.

[Télécharger l’APK Android installable, version 0.1.0](https://raw.githubusercontent.com/CorbetQ/PepsHome/v0.1.0/downloads/v0.1.0/PepsHome-0.1.0-debug.apk) · [Autres fichiers et empreintes SHA-256](downloads/v0.1.0)

## Android

Application native Kotlin, Jetpack Compose, Material 3 et Room. Android 8 ou ultérieur. Icône adaptative turquoise avec silhouette de maison, couche monochrome pour le lanceur à partir d’Android 13 et petite icône de notification à fond transparent. Les lanceurs compatibles appliquent leur masque et leur palette.

Avec un JDK 17 et les outils Android CLI, définir ANDROID_HOME puis lancer depuis la racine du dépôt :

```sh
sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"
./gradlew testDebugUnitTest assembleDebug assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Le build debug est installable et utilise l’identifiant fr.pepshome.app.debug. La variante release utilise fr.pepshome.app et nécessite la clé de signature de distribution. Les données invitées sont enregistrées dans la base privée de l’application et sont supprimées à la désinstallation.

La version autonome démarre en mode local. Pour une instance PepsGoal disposant du module Home, compiler avec `-Ppepshome.api=https://votre-serveur`. Le bouton Connexion PepsGoal ouvre alors l’espace du compte. Actualiser permet de récupérer les modifications d’un autre appareil. Les jetons restent en mémoire, la déconnexion révoque le jeton de renouvellement. Les modifications du compte nécessitent une connexion. Le contenu invité reste sur l’appareil.

## Web et serveur

`python3 -m http.server 8767 --directory web` ouvre la version locale sur http://localhost:8767. Les données invitées sont propres au navigateur et à l’origine du site. Utiliser localhost ou HTTPS pour les API de stockage et de verrouillage entre onglets. Pour activer un backend dans cette version autonome, configurer apiOrigin dans web/config.js.

Le dossier [platform](platform/README.md) fournit le correctif à appliquer sur la plateforme existante, la configuration, le contrat et la procédure de test. L’activation de l’intégration se fait côté serveur et côté client.

## Périmètre de la version 0.1

Cette première livraison couvre les logements et le planning de départ. Le partage de foyer, l’inventaire, l’énergie, l’entretien, les documents, les cartons, le tableau Peps Suite, le SSO OIDC et la synchronisation différée des écritures du compte restent à développer. Le client utilise l’authentification existante de PepsGoal pour les instances intégrées.
