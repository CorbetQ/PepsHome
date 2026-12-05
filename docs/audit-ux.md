# Audit ergonomique de PepsHome 0.5.0

## Périmètre et méthode

La question étudiée est celle d’un foyer qui prépare son déménagement. Peut-il identifier sa prochaine échéance, travailler dans le bon logement et retrouver une preuve sans connaître le classement de l’application ?

L’examen porte sur les cinq destinations, les paramètres, les 19 types de fiches et les parcours transversaux sur Android et le web. Il associe lecture des écrans et du catalogue, inspection de la sémantique et parcours exécutés dans Chromium. Les positions ci-dessous ont été mesurées **avant la refonte** dans la version publiée, en mode local clair, à 390 × 844 pixels CSS, défilement initial nul. Deux logements fictifs, un salon, quatre équipements avec références et une tâche en retard alimentaient le premier dossier. Les constats Android issus de la lecture de Compose sont signalés distinctement. Aucun temps de réalisation ni score de satisfaction n’a été mesuré auprès d’habitants. [Version auditée](https://github.com/CorbetQ/PepsHome/tree/v0.5.0)

## Constats et décisions

| Priorité | Situation observée en version 0.5 | Modification à éprouver |
| --- | --- | --- |
| Haute | Accueil web. « Accès rapides » commence à 452 px, « Prochaine action » à 668 px, « Déménagement » à 1 361 px et « États des lieux de sortie » à 1 653 px. Dans la capture d’un autre dossier de deux logements, le deuxième vers de la prochaine action est masqué par la barre basse. Sur Android, compte, contexte, création et sélection du logement précèdent la prochaine action. | Donner la première place utile au logement actif et à son échéance. Maintenir les rendez-vous, les dossiers et les outils à des endroits stables. |
| Haute | Inventaire web. La première fiche commence à 880 px, sous le premier écran. Cette fiche occupe 652 px et expose quatre boutons. La deuxième commence vers 1 564 px. Sur les deux plateformes, les champs renseignés de chaque équipement, son historique et des commandes sont développés dans la liste. | Montrer nom, pièce et état dans la liste. Donner l’accès au détail, aux références et aux actions contextuelles depuis la fiche. Limiter l’espace réservé aux exports avant le premier résultat. |
| Haute | Documents, checklist, cartons, devis et achats, variantes du plan, éléments du plan, comparatifs photo et remises des clés se partagent « Plus ». Un sélecteur expose huit intitulés, sans montrer leurs relations. L’export du dossier d’intervention précède même une liste de cartons. | Nommer les parcours selon les intentions du foyer et regrouper préparation du départ, documents et plans. Conserver l’accès à chacun des huit types. |
| Haute | Dans Chromium, quand le focus est sur le sélecteur de rubrique ou de logement, un changement reconstruit le DOM. Le focus retourne à `body` dans les deux cas. En profil partagé en lecture seule, ouvrir une échéance de rendez-vous ou de contrat depuis le calendrier appelle une branche qui ne montre aucun détail sur Android ; le web redessine l’écran. | Rétablir le focus après changement de contenu et annoncer le contexte actif. Présenter le détail en lecture seule ou rendre l’échéance explicitement informative. |
| Moyenne | La création d’un équipement présente dix-huit champs pour un seul obligatoire. La fiche du logement en présente quinze pour un seul obligatoire. Sur Android, les boutons associés aux références absentes sont désactivés et invitent à créer la fiche associée. | Grouper les champs selon la tâche. Commencer par les données indispensables, puis afficher les options et les valeurs déjà saisies en édition. Identifier le prérequis et le chemin qui permet de le créer. |
| Moyenne | Sur smartphone, chaque logement web ajoute un bouton avant le contenu de la rubrique. Sur Android l’accueil superpose un bouton « Ajouter un logement » et un sélecteur du logement actuel ; les paramètres présentent un bouton par logement. | Assurer un repère de contexte permanent et compact. Conserver ajout et changement dans les paramètres, noms lisibles, état actif explicite et choix mémorisé par espace. |
| Moyenne | En énergie, un compteur peut afficher son identifiant CSV technique avant les tendances, le montant et la saisie de relevé. Dans l’entretien, attribution, réalisation et liaison éventuelle à un objectif se côtoient avec les commandes de modification. | Prioriser l’index ou l’intervention datée et son action. Déplacer les identifiants d’import, les tâches d’administration et les archives vers des détails identifiables. |
| Moyenne | Sur le web, « Supprimer » et « Archiver » sont adjacents à « Modifier » sur la carte de fin de contrat. Les réglages réunissent dans un même flux logement, confort, restauration, thème, données, partage et version. L’export du foyer et sa suppression figurent dans le même panneau. | Distinguer réglages courants, sauvegardes et actions sensibles. Garder la portée explicite et le choix sûr dans la confirmation. |
| Moyenne | « Aucune fiche pour ce logement » s’applique à des situations très différentes. Dans une recherche croisée vide, aucun indice ne distingue la saisie attendue de l’absence de correspondance. Les erreurs des outils privés remontent parfois au bandeau général. | Nommer ce qui manque. À la première utilisation, proposer l’action locale pertinente, puis distinguer aucun résultat, lecture seule et échec récupérable. Placer le retour près de l’action. |

Les mesures de hauteur dépendent des noms, de la fenêtre et de la taille de police. Les priorités hautes concernent la découverte d’une action principale, le repérage pendant une interaction ou un accès sans résultat ; les priorités moyennes portent sur le coût de lecture, la prédictibilité ou la prévention d’erreur. [Catalogue](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/web/catalog/sections.json) · [Navigation Android](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/app/src/main/java/fr/pepshome/app/HomeActivity.kt) · [Fiches Android](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/app/src/main/java/fr/pepshome/app/RecordsUi.kt) · [Écrans web](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/web/workspace.js) · [Logements web](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/web/home.js)

## Éléments à préserver

- Navigation principale avec texte et pictogramme, en bas sur téléphone et latérale sur grand écran. Les couleurs de rubrique accompagnent les libellés.
- Saisie possible au clavier pour les dates et heures, fuseau du logement affiché lors des rendez-vous, retour du focus au déclencheur du calendrier.
- Confirmation distincte pour les opérations sensibles, annulation possible et action sûre sélectionnée dans la confirmation web.
- Choix entre thème clair, sombre ou système, lecture confort, compte connecté ou utilisation locale. Un logement partagé en lecture seule conserve la consultation et les liens vers les objets associés.

[Navigation et contrôles natifs](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/app/src/main/java/fr/pepshome/app/Atelier.kt) · [Calendrier web](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/web/schedule.js) · [Confirmations](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/web/confirmation.js)

## Protocole de contre-audit

| Parcours | Vérification observable |
| --- | --- |
| Première ouverture | Le premier logement peut être créé depuis l’état vide. Le nom saisi devient le contexte actif. |
| Déménagement | Depuis les paramètres, créer le logement d’arrivée, sélectionner à nouveau celui du départ, fermer et rouvrir. Vérifier le nom actif et les dossiers de chaque logement. |
| Aujourd’hui | Avec une échéance réelle, vérifier que le libellé complet et son action sont visibles sans chevauchement avec la navigation. Ouvrir puis revenir à l’accueil. Vérifier le cas sans échéance. |
| Lire et modifier | Avec plusieurs équipements, vérifier que deux éléments successifs peuvent être distingués, ouvrir une fiche, modifier un champ secondaire et contrôler sa persistance. Vérifier qu’une liste vide ou filtrée explique sa situation. |
| Énergie et entretien | Depuis un compteur, saisir un relevé ; depuis une tâche, consigner sa réalisation. Vérifier le résultat en revenant dans la rubrique. |
| Dossiers | Retrouver la preuve d’achat, les cartons, le comparatif de photos et la remise des clés. Vérifier chaque ancien type de dossier et les opérations disponibles dans le détail. |
| Réglages et sécurité des actions | Retrouver lecture confort, mise à jour et sauvegarde. Ouvrir puis annuler une action sensible. En lecture seule, vérifier les liens de consultation et l’absence de commandes d’écriture. |
| Navigation inclusive | Sur le web, parcourir au clavier les sélecteurs, boîtes de dialogue et destinations ; vérifier cible, ordre et restauration du focus, contrastes et débordements à 320 px ou avec texte agrandi. Sur Android, inspecter les rôles, libellés, sélection, cibles tactiles et actions avec texte agrandi. |
| Revue visuelle | Comparer des captures du même logement, de la même rubrique et au même format. Indiquer la plateforme, la taille et la méthode de rendu ; distinguer capture native, navigateur mobile et maquette. |

Les parcours connectés, le lecteur d’écran sur téléphone physique et l’utilisation en situation de déménagement requièrent des vérifications propres. Le contre-audit doit préciser lesquels ont été exécutés et les limites de ses observations. [Tests web de référence](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/tests/ui_browser.py) · [Tests multi-logements](https://github.com/CorbetQ/PepsHome/blob/v0.5.0/tests/housing_browser.py)
