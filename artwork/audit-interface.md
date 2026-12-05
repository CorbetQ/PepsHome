# Audit de l’interface PepsHome 0.4

L’inventaire porte sur les écrans Android du module `fr.pepshome.app`, les vues web du logement, leurs états secondaires et les fenêtres ouvertes depuis ces vues. Les fenêtres fournies par le système ont été distinguées des dialogues que le client dessine lui-même.

| Parcours | Composants repris |
| --- | --- |
| Lancement et navigation | Fond de lancement prune sur Android 12+, icône PepsHome, contraste des barres Android selon le thème, navigation mobile et tablette. |
| Logements et déménagement | Formulaires, sélection du logement, dossiers archivés, échéance du bail, calendrier, rendez-vous, heures, rappels et confirmation de suppression. |
| Énergie | Fiches de compteur, relevés, listes, tarifs, factures, aperçu d’import, choix des périodes et barres des graphiques. |
| Inventaire et entretien | Recherche, fiches, menus de rubriques, consommables, garanties, validation de tâches et actions de suppression. |
| Documents, plans et intégrations | Pièces jointes, OCR, boutons d’export, formulaires des variantes, consentements météo et capteurs, paramètres liés à Goal. |
| Compte et foyer | Connexion, champs de mot de passe, invitations, rôles, révocation, erreurs et conflits de synchronisation. |
| Paramètres | Choix du thème et de l’accent, plages silencieuses, demandes de permission, état des vérifications et commandes de mise à jour. |

Les actions principales ont un fond plein. Les actions secondaires utilisent une bordure ou un lien souligné. Les actions de suppression portent leur libellé et une couleur dédiée. Les fiches portent une tranche colorée. Les dialogues emploient un bandeau prune et gardent leurs boutons accessibles pendant le défilement du formulaire. Les listes, cases et contrôles de saisie conservent leurs rôles pour les technologies d’assistance.

Le calendrier accepte le choix d’un jour et la saisie directe. Les heures de rendez-vous conservent leurs minutes. Les réglages de silence conservent leur précision à l’heure. Les sélecteurs de fichiers, l’autorisation des notifications, le navigateur d’identité et l’installation de l’APK sont rendus par Android ou par le navigateur externe.

## Vérification

Les tests Compose ouvrent les paramètres, suivent les raccourcis du logement et saisissent une fin de contrat le 29 février 2028. Ils vérifient que l’annulation du calendrier préserve cette date. Les tests navigateur couvrent la navigation au clavier, le mode sombre, les mouvements réduits, les formulaires, la confirmation avec Échap et la restitution du focus. Les contrôles axe portent sur les vues visitées. Une revue TalkBack sur un téléphone physique reste à effectuer.
