# Vérifications de la version 0.1.0

| Vérification | Résultat |
|---|---|
| JDK 17, Android SDK 35, Gradle CLI | assembleDebug et assembleRelease réussis |
| Tests Android JVM | 3 réussites, dont persistance Room après réouverture, suppression en cascade, heure inexistante et heure ambiguë en Europe/Paris |
| Inspection des APK | Manifeste, activité de lancement, identifiants et alignement vérifiés. Signature debug vérifiée avec apksigner |
| Scénario web Chromium, largeur 390 px | Création de deux logements, échéance et rendez-vous sur le premier, persistance après rechargement et isolation du second |
| Scénario web avec PostgreSQL | Un compte PepsGoal existant retrouve la même échéance dans deux sessions de navigateur indépendantes |
| Tests plateforme | Compilation shared, typecheck, 37 tests unitaires, build web et scénario e2e.mjs réussis |
| Scénario e2e-home.mjs | Deux logements, contrôles d’accès, date invalide, doublon de rendez-vous, modification concurrente et suppression vérifiés |
| Intégration du correctif | Application sur une copie de la révision de référence et comparaison du résultat |

Les tests Android utilisent Robolectric. Le rendu sur un lanceur Samsung et la réception d’un rappel sur un téléphone physique restent à vérifier.
