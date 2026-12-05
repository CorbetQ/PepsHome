# Le carnet du logement

Le logement est le contexte de travail de PepsHome. Une personne qui déménage doit pouvoir répondre à trois questions en ouvrant l’application : « Dans quel logement suis-je ? », « Qu’est-ce qui arrive ? » et « Où agir ? ». Ces questions déterminent l’ordre des écrans, les composants et les libellés sur Android et sur le web.

## Du constat à la décision

| Situation | Décision | Comment la vérifier |
| --- | --- | --- |
| Deux logements pendant un déménagement | Afficher le nom actif au début du parcours. Rassembler sélection et création dans les paramètres. | Changer de logement, revenir à l’accueil puis rouvrir l’application. Le contexte et les échéances doivent correspondre. |
| Une visite approche | Donner la priorité à l’échéance réelle. Rapprocher sa date, son objet et l’action qui ouvre la fiche. | Sur téléphone, chercher sa prochaine visite avant de faire défiler les raccourcis. |
| Plusieurs factures ou équipements se ressemblent | Donner un titre et un résumé à chaque fiche. Réserver les pièces, les actions de gestion et l’historique à la consultation du détail. | Rechercher deux fiches proches, identifier la bonne puis ouvrir son détail. |
| Huit types de fiches se partageaient « Plus » | Regrouper les accès par travail à accomplir. Garder les termes concrets « Cartons », « Documents » et « Remise des clés » visibles à l’endroit du choix. | Trouver les cartons en partant de l’accueil sans essayer chaque type de fiche. |
| De nombreuses préférences et commandes sensibles | Regrouper les réglages par sujet et différencier une modification courante d’une opération destructive. | Changer le logement ou la lecture confort, puis quitter avec la sélection conservée. |

Les choix d’organisation proviennent de l’audit de la version 0.5 et de quatre études de parcours produit. [Audit initial](audit-ux.md) · [Recherche et normes](recherche-ux.md)

## Langage visuel

L’ivoire du fond et le vert encre des actions donnent l’aspect d’un carnet. Les touches de couleur servent à reconnaître une rubrique au fil de la navigation. Chaque rubrique garde un nom lisible, une position stable et un état de sélection explicite.

| Rôle en thème clair | Valeur de référence | Usage |
| --- | --- | --- |
| Fond / surface de lecture | `#F7F5EF` / `#FFFEFA` | Distinguer une page d’une zone interactive ou d’un panneau. |
| Texte / texte secondaire | `#202E2A` / `#50635C` | Titres et valeurs, puis métadonnées et explications. |
| Action / sélection douce | `#184F41` / `#DFEDE3` | Action principale et fond de sélection en accent par défaut. |
| Séparateur décoratif | `#C0CAC2` | Grouper les lignes. Employer un contour plus contrasté quand il identifie un champ. |
| Repères des cinq destinations | `#F3AB93` · `#EBC873` · `#ACD3BB` · `#CDBDDD` · `#ACD2DE` | Accueil, Énergie, Inventaire, Entretien, Dossiers. Associer encre sombre et libellé aux pastels. |

Employer une **sérif pour les titres de page**, la sans-sérif système pour les contrôles, les notes et les chiffres. Garder ensemble une valeur et son unité. Laisser les noms de logements, les tâches et les messages revenir à la ligne. Le thème sombre et les accents personnalisés doivent conserver la hiérarchie. Une date dépassée ou une erreur se nomme en toutes lettres.

Sur la surface claire, le contraste calculé par luminance relative atteint **14,01:1** pour le texte principal et **6,34:1** pour le texte secondaire. Le texte ivoire sur le vert d’action atteint **9,32:1**. Le séparateur décoratif atteint **1,67:1** sur la surface ; la délimitation indispensable d’un champ requiert une couleur plus forte. [Méthode de calcul du W3C](https://www.w3.org/TR/WCAG22/#dfn-contrast-ratio)

La grille de référence utilise **4, 8, 12, 16, 24 et 32** unités. Réserver le petit espacement aux éléments d’une même information, le moyen à l’intérieur des composants, le grand entre deux groupes. Le rayon de référence d’un panneau est de **16** unités. La cible tactile de projet est de **48 dp sur Android et 48 pixels CSS sur le web**. La taille d’un pictogramme peut rester inférieure à sa surface d’appui.

[Télécharger la planche de palette et de typographie (PDF)](../artwork/refonte/palette-et-typographie.pdf)

## Composants et états

| Composant | Contenu et interaction |
| --- | --- |
| Contexte du logement | Nom actif, accès au changement, titre de destination. La sélection se retrouve dans les paramètres. |
| Agenda | Prochaine action, date lisible et accès au calendrier. En l’absence d’échéance, expliquer l’état vide et permettre d’en planifier une. |
| Navigation | Cinq destinations stables avec libellés. Sur mobile, préserver la place du contenu et des commandes au bas de l’écran. Sur écran large, déplacer la navigation sur le côté. |
| Liste et fiche | Nom puis informations utiles au choix. L’ouverture du détail donne accès aux pièces, à la modification et aux opérations liées. Rendre les actions compatibles avec les droits du logement. |
| Formulaire | Un libellé persistant par champ, l’unité près de la saisie et une action d’enregistrement nommée. À la validation, conserver le contenu et rendre la correction repérable. |
| Dialogue et confirmation | Nommer l’objet concerné et l’effet de l’action. Offrir une sortie explicite. À la fermeture, ramener le focus au déclencheur s’il existe encore. |
| État vide, erreur, indisponibilité | Donner la cause connue et une action possible. Une absence de données et une valeur mesurée à zéro ont des libellés distincts. |
| Mouvement | Limiter les transitions aux changements d’état. Respecter la préférence de réduction de mouvement et rendre l’écran compréhensible dès sa position finale. |

## Vérifier une évolution

Tester dans les deux thèmes, à 320 pixels CSS, au clavier, avec agrandissement du texte et avec un nom de logement long. Une vérification au lecteur d’écran doit contrôler l’ordre de lecture, l’état sélectionné, le libellé des boutons et la fermeture des dialogues. Documenter les contrôles réellement exécutés et les limites dans le rapport de vérification. [Vérification de la refonte](verification-ux.md)

Les références d’implémentation sont les styles et composants de PepsHome. [Styles web](../web/home.css) · [Composants Android](../app/src/main/java/fr/pepshome/app/AtelierControls.kt) · [Composition Android](../app/src/main/java/fr/pepshome/app/Atelier.kt)
