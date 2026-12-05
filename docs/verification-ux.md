# Contre-audit de la refonte PepsHome

La vérification porte sur les parcours Android et web de la version 0.6.0. Le contrôle web compare Chromium 156 en français à la version 0.5.0 figée au commit `ae0fc78`. Les données de démonstration sont fictives. Les tests connectés utilisent deux comptes créés sur une API et une base PostgreSQL locales.

## Trouver la prochaine action

La mesure indique la distance en pixels CSS entre le haut de la fenêtre et le début du bouton de l’échéance. Le logement contient une pièce, un équipement, une tâche due aujourd’hui et un contrat qui se termine dans 19 jours. La fenêtre mesure 844 px de haut, le défilement est à zéro et les animations sont réduites.

| Largeur et texte | Version 0.5.0 | Version 0.6.0 |
| --- | ---: | ---: |
| 390 px, texte normal | 648 px | 197 px |
| 320 px, texte normal | 819 px | 258 px |
| 320 px, texte à 200 % | 1 926 px | 543 px |
| 1 280 px, texte à 200 % | 813 px | 368 px |

À 390 px, le nom du logement et l’échéance sont visibles ensemble. Une personne au clavier peut suivre « Aller au contenu », puis appuyer sur Tab et Entrée pour ouvrir directement la tâche. Les captures comparatives utilisent un second dossier de démonstration commun à Android et au web. [Captures et conditions de rendu](../artwork/refonte/README.md)

## Parcours vérifiés

| Contrôle | Constat |
| --- | --- |
| Premier logement et déménagement | Création depuis l’accueil vide, création du second logement depuis les paramètres, sélection du premier et rechargement. Le logement et la préférence Lecture confort restent sélectionnés. La comparaison et le calendrier mensuel s’ouvrent. |
| Inventaire | Ouverture d’une fiche repliée au clavier, modification du nom et du numéro de série dans les informations complémentaires. La recherche sans résultat, puis l’effacement du filtre, affichent les bons états. |
| Dossiers | Les huit entrées réparties dans les trois groupes ouvrent chacune la rubrique attendue. Le bouton de création correspond au type sélectionné. Le changement de rubrique conserve le focus. |
| Énergie et entretien | Création d’un compteur et d’un relevé, création d’une tâche mensuelle, validation et calcul de l’échéance suivante. Les raccourcis ouvrent les destinations attendues. |
| Documents et contrat | Ajout d’une pièce jointe PDF et récupération de la version enregistrée. Sélection du 29 février 2028 dans le calendrier, annulation du formulaire et annulation de l’archivage. |
| Compte connecté | Après connexion, ajout hors ligne, resynchronisation au retour du réseau et consultation de la nouvelle fiche dans une seconde session. Le lien du tableau Peps Suite a aussi été suivi dans les deux sens. |
| Partage en lecture seule | Une seconde personne accepte le partage. Elle peut ouvrir la fin de contrat depuis l’accueil, fermer la consultation, puis ouvrir le détail de l’équipement. L’interface masque les commandes de modification et l’API refuse l’écriture avec le statut 403. |
| Accessibilité web | axe-core 4.14.1, règles WCAG A et AA activées sur les dix états du scénario de régression. Aucune violation détectée sur ces états. Les six destinations ont été parcourues dans quatre configurations de largeur et de taille de texte, sans défilement horizontal du document. |

Les dix états axe couvrent l’accueil mobile, les paramètres sombres, les dossiers groupés, l’accueil sur ordinateur en thème sombre, Énergie, Inventaire, Entretien, le calendrier à texte agrandi, le formulaire de logement et la confirmation de l’archivage. Le contrôle du texte à 200 % utilise une taille racine doublée. Le contrôle du clavier inclut la navigation par Tab, les sélecteurs, les fiches dépliables et la fermeture par Échap. À 320 × 750 et texte à 200 %, l’audit a relevé 29 px de débordement à l’intérieur du calendrier. Après correction, sa grille occupe les 306 px disponibles, sans défilement horizontal. Échap rend le focus au bouton qui a ouvert le calendrier.

[Parcours métier et axe](../tests/ui_browser.py) · [Navigation et reflow](../tests/ux_browser.py) · [Multi-logements](../tests/housing_browser.py) · [Compte connecté](../tests/connected_browser.py) · [Partage en lecture](../tests/reader_browser.py)

## Vérification Android

Les treize tests Android sont passés sous Robolectric, sans échec, erreur ni test ignoré. Ils comprennent quatre tests d’interface, un scénario de navigation en grand texte, sept tests de gestion, planning et persistance, ainsi qu’un scénario de capture. Les assertions d’interface couvrent le thème sombre et les mises à jour, les raccourcis, le répertoire Dossiers, les champs complémentaires et la date du bail. Le test Android en texte à 200 % vérifie à 320 dp la sélection de deux logements, l’ouverture du calendrier et l’accès à la création d’un carton. Le scénario de capture valide l’accueil, l’inventaire et les paramètres d’un logement renseigné.

À la lecture des captures, l’accueil présente d’abord l’échéance et son calendrier. L’inventaire permet de distinguer deux équipements avant de déplier leur détail. Le logement actif et l’ajout d’un logement apparaissent ensemble dans les paramètres. En mode sombre, l’icône et le libellé de la destination sélectionnée restent présents. [Tests d’interface](../app/src/test/java/fr/pepshome/app/InterfaceTest.kt) · [Test Android à 200 %](../app/src/test/java/fr/pepshome/app/LargeTextNavigationTest.kt)

## Portée

Les captures Android proviennent du rendu Compose sous Robolectric. Les constats de lisibilité et d’espacement reposent sur ces rendus et sur Chromium. Une séance avec des habitants, un essai TalkBack sur téléphone physique et une vérification sur Safari restent nécessaires pour mesurer la compréhension des libellés, le temps de réalisation et la compatibilité avec d’autres modes d’interaction.
