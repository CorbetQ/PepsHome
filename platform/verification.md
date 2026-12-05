# Vérifications de la version 0.2.0

| Vérification locale | Résultat |
| --- | --- |
| Android CLI avec SDK 35 et JDK 17 | APK debug signé et release non signé générés. Les huit tests Android passent, dont la migration Room et le parcours Compose des paramètres. |
| Identité des APK | Android apksigner valide la variante debug. La signature SHA-256 est identique à celle du debug 0.1.0. |
| Métier JavaScript | Sept tests couvrent les relevés, les tarifs successifs, les mensualités et régularisations, le dédoublonnage CSV, la prévision et la récurrence. |
| Plateforme | TypeScript, build serveur et web, 38 tests unitaires. Les migrations ont été appliquées sur PostgreSQL de développement. |
| Tests d’intégration | Compte Goal existant, dossier sur deux clients, rejet d’accès d’un tiers, invitation et révocation, pièce jointe privée, conflits, rejeu, consentement et correction d’un événement Goal. Tests PKCE avec fournisseur OIDC local sous TLS. |
| Navigateur | Création d’un logement, d’une pièce, d’un équipement, d’un relevé et d’une tâche, persistance, pièce jointe, édition hors ligne puis reconnexion dans deux contextes authentifiés. Axe a vérifié l’accueil mobile clair, les paramètres mobiles sombres et l’accueil bureau sombre. |

Les tests web métier se lancent avec `node --test tests/*.test.mjs` (Node 22+). Les scénarios navigateur utilisent Python Playwright, Chromium et axe-core. Pour le parcours invité, fournir `GUEST_URL`, `AXE_JS` et éventuellement `CHROMIUM`. Pour le parcours connecté, fournir `API_URL` et `HOME_WEB_URL` de la plateforme de test, puis lancer `python tests/connected_browser.py`.

## Confidentialité et exploitation

Les logements, factures, dates, pièces jointes et identifiants d’équipement peuvent être sensibles. En mode invité, les données restent sur l’appareil. Le compte envoie ses dossiers au serveur choisi pour la synchronisation. Une invitation donne au membre accepté accès au dossier concerné. Le consentement au résumé Peps Suite porte sur des agrégats. Les documents et les adresses restent exclus du résumé. L’OCR Android extrait le texte sur l’appareil à la demande.

Le propriétaire peut retirer un membre, supprimer un logement et ses pièces jointes, ou exporter ses données. Les paramètres web permettent l’export JSON et l’effacement des données Home avec confirmation. La révocation globale empêche le renouvellement des sessions. Un jeton d’accès existant peut rester valide jusqu’à 15 minutes. Une copie déjà exportée ou téléchargée relève de son détenteur.

## Points restant à valider ou à développer

* Production PepsID, fournisseur OIDC, instances Home Assistant, accès Enedis/GRDF, transport Budget et résumés Food/Mobilité dépendent de services ou d’autorisations externes. Le connecteur financier est livré comme contrat testé, sans transmission.
* Le module 2D fonctionne avec les dimensions saisies. Vue 3D, import GLB, scan QR, notifications push distantes et traduction complète restent à développer. Les rappels Android sont locaux.
* Le journal du dossier web conserve les 256 dernières modifications. Le cache hors ligne des membres invités, la résolution champ par champ et les fichiers privés du compte hors ligne restent à étendre.
* Les contrôles automatisés d’accessibilité couvrent trois états web et un parcours Compose. La validation TalkBack sur appareil physique, les très grandes polices, les différentes versions One UI et l’installation effective d’une future mise à jour restent à vérifier.
* La sauvegarde chiffrée, les durées de rétention des copies, les métriques et la restauration doivent être définies et vérifiées sur l’hébergement choisi. Les documents du serveur requièrent un stockage chiffré par l’exploitant. Les domaines Home utilisent le contrôle d’accès du serveur.

L’audit npm des dépendances de production de l’ensemble du monorepo recense 59 alertes, dont deux critiques et 19 élevées. Leur portée doit être examinée par workspace avant l’activation en production.
