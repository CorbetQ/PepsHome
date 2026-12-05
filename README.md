# PepsHome

<img src="artwork/pepshome.png" alt="Icône turquoise de PepsHome" width="100">

PepsHome réunit les dossiers des logements qu’on occupe, qu’on prépare ou qu’on quitte. Chaque logement conserve son inventaire, ses compteurs, ses documents et son planning. Le mode **Sur cet appareil** fonctionne dès le premier lancement.

**[Installer PepsHome 0.6.0 pour Android](https://raw.githubusercontent.com/CorbetQ/PepsHome/v0.6.0/downloads/v0.6.0/PepsHome-0.6.0-debug.apk)** · [Empreintes et variante de distribution](downloads/v0.6.0)

Dans **Paramètres → Logement actif**, créez le logement d’arrivée ou revenez au logement de départ. Le dernier choix est mémorisé sur cet appareil.

## Refonte ergonomique 0.6

Le logement actif et la prochaine échéance ouvrent le carnet. Les listes donnent un aperçu de chaque fiche, puis un appui en révèle le détail. L’onglet **Dossiers** rassemble les documents, le déménagement et les plans.

[Comparer les écrans avant et après (PDF)](artwork/refonte/comparatifs.pdf) · [Audit initial](docs/audit-ux.md) · [Étude de quatre applications](docs/recherche-ux.md) · [Design system](docs/design-system.md) · [Vérification finale](docs/verification-ux.md)

## Nouveautés de la version 0.5

| Parcours | Fonctions |
| --- | --- |
| Organiser sa journée | Calendrier par semaine ou par mois, prochaine action à ouvrir, création depuis une fiche et recherche dans plusieurs logements. |
| Préparer un déménagement | Comparaison des logements, suivi des frais prévus, engagés et payés avec dépôt récupérable à part, étiquettes QR privées pour les cartons, suivi de la remise des clés. |
| Faire l’état des lieux | Dans **Dossiers → Documents**, joignez les photos JPEG ou PNG. Dans **Comparatifs photo**, associez l’entrée et la sortie au même point de la pièce, notez les réserves et exportez le PDF. |
| Retrouver les preuves | Carnet par pièce accessible depuis le plan, historique par équipement, vérification des preuves d’achat, photos et numéros de série manquants. |
| Entretenir le logement | Attribution de tâches, enregistrement de leur réalisation et modèles saisonniers adaptés aux équipements. |
| Comprendre l’énergie | Lecture locale d’une photo de compteur avec validation manuelle, décomposition de l’écart entre deux factures et suivi après dépassement du seuil de consommation. |
| Préparer et conserver un dossier | Sélection des pièces d’un dossier d’intervention à exporter en ZIP, restauration locale d’un logement avec aperçu des doublons et mode Lecture confort dans les paramètres. |

La version 0.3 adopte une couverture illustrée, des onglets colorés par rubrique et des accès directs aux compteurs, aux équipements et à l’entretien. Les libellés, les pictogrammes et l’état sélectionné accompagnent chaque couleur.

[Accueil web sur mobile](artwork/accueil-mobile.png) · [Accueil web sur ordinateur](artwork/accueil-bureau.png)

Les formulaires, fiches, calendriers, sélecteurs horaires, menus et confirmations adoptent cette présentation dans la version 0.4. [Audit par parcours](artwork/audit-interface.md) · [Calendrier Android](artwork/calendrier-android.png) · [Calendrier web sur mobile](artwork/calendrier-mobile.png)

## Prendre en main l’application

Dans **Accueil**, ajoutez un logement, indiquez son fuseau horaire et sa fin de contrat. Planifiez les états des lieux de sortie avec leur date et leur heure. Ajoutez le logement d’arrivée pour préparer le déménagement. L’archivage conserve les dossiers consultables.

| Destination | Ce que vous pouvez y faire |
| --- | --- |
| Accueil | Sélectionner un logement, renseigner sa description et ses pièces, organiser les états des lieux. |
| Énergie | Saisir ou importer des relevés, suivre les remplacements de compteurs, enregistrer les tarifs et les factures, consulter les estimations. |
| Inventaire | Classer les équipements, garanties, consommables et réparations. Exporter un inventaire d’assurance. |
| Entretien | Programmer, reporter et valider les tâches récurrentes, distinguer intervention professionnelle et entretien courant. |
| Dossiers | Classer les documents, préparer cartons et dépenses, dessiner des variantes de plan 2D et consulter les intégrations disponibles. |

**Paramètres** permet de choisir le thème et l’accent. Sur Android, ouvrez **Mises à jour** pour rechercher une version, la télécharger et ouvrir l’installateur système. PepsHome vérifie le canal, la version, l’identifiant Android, l’empreinte SHA-256 et la signature installée. Les personnes utilisant la 0.1 doivent installer la version actuelle une fois depuis le lien ci-dessus. L’APK debug conserve l’identité Android de la distribution 0.1. La variante release requiert la clé privée du distributeur.

## Exécuter localement

Android 8 minimum, JDK 17, SDK 35. L’icône du lanceur possède une couche monochrome pour les thèmes Android 13+ et une variante de notification à fond transparent.

```sh
sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"
./gradlew testDebugUnitTest assembleDebug assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Le web local démarre avec `python3 -m http.server 8767 --directory web`. Ouvrez http://localhost:8767. Le mode invité stocke les dossiers dans le navigateur ou dans la base privée Android. Un changement de compte conserve la séparation entre les dossiers invités et les dossiers personnels. Exportez les données à conserver avant de supprimer l’application ou les données du navigateur.

Pour connecter une instance de développement, configurez l’origine API dans `web/config.js` ou l’option Gradle `-Ppepshome.api=https://votre-instance`. Le serveur intégré doit être disponible. Les membres invités utilisent le mode connecté. Les versions concurrentes d’un dossier demandent une résolution explicite. Les photos et PDF sont limités à 4 Mio par fichier. Sur Android, l’OCR local propose un texte modifiable et traite la première page d’un PDF.

[Architecture, intégration et limites](platform/README.md) · [Vérifications et confidentialité](platform/verification.md)
