# Comparer les écrans de PepsHome

Le jeu de démonstration comprend deux logements fictifs, l’Appartement des Tilleuls et la Maison du Canal. Le premier comporte deux pièces, deux équipements, un compteur, une tâche d’entretien, une attestation d’assurance et un état des lieux de sortie. Les séries « avant » et « après » utilisent les mêmes données et ouvrent chaque écran en haut de page.

| Série | Configuration | Parcours capturés |
| --- | --- | --- |
| Android | Interface Compose de l’application, rendu graphique natif avec Robolectric API 33, français, 390 × 844 dp, densité mdpi | Accueil, inventaire et paramètres |
| Web mobile | Chromium en français, 390 × 844 pixels CSS, densité 1 | Accueil, inventaire, ajout d’un équipement, paramètres, dossiers (ancien onglet Plus) et énergie en thème sombre |
| Web bureau | Chromium en français, 1 440 × 900 pixels CSS, densité 1 | Accueil, inventaire, ajout d’un équipement et paramètres |

Les originaux PNG portent le nom de la plateforme, la version (« avant » ou « apres »), puis l’écran. La référence « avant » correspond au commit `ae0fc78` de la version 0.5.0. Les captures Android proviennent du rendu de l’activité dans le banc de test. L’interaction physique sur un téléphone relève d’une vérification distincte.

Sur le web mobile, la tâche « Vérifier le filtre de la hotte » occupait les lignes 734 à 800 du premier écran. La barre de navigation commençait à 776 pixels et en recouvrait la fin. Après la refonte, le même bouton occupe les lignes 197 à 245. La date, le titre et le calendrier sont visibles avant tout défilement. Ce relevé mesure la position des commandes dans le scénario illustré.

[Comparaison Android](comparatif-android.png) · [Comparaison web mobile](comparatif-mobile.png) · [Carnet des comparaisons en PDF](comparatifs.pdf)
