# Intégration à pepsgoal-platform

Le correctif s'applique au commit `fc491d76c6315b556afe55bd5e735cbf1556687c` de CorbetQ/pepsgoal-platform. Il ajoute le schéma partagé, la migration 0012, les routes privées et le module web sous /home/. Le répertoire web à la racine de PepsHome permet également de servir le client seul. Les changements de plateforme sont livrés ici pour revue avant toute intégration.

Depuis une copie locale de pepsgoal-platform, sur une branche dédiée, appliquer `git am /chemin/vers/PepsHome/platform/home.patch`. Utiliser un PostgreSQL de développement et les variables décrites dans apps/server/.env.example. Construire packages/shared avant le serveur.

```sh
npm ci
npm run build -w packages/shared
npm run typecheck
npm test
npm run build -w apps/server
node apps/server/dist/migrate.js
HOME_ENABLED=true npm run dev:server
```

Dans un autre terminal, construire le web avec `HOME_ENABLED=true PEPSGOAL_API=http://localhost:8080 npm run build:web`. Servir apps/web/dist sur une origine autorisée par CORS_ORIGINS. Exécuter `API_URL=http://127.0.0.1:8080 node apps/server/test/e2e-home.mjs` sur ce serveur de test.

## Contrat et stockage

Les clients utilisent les comptes et les sessions PepsGoal existants. La clé primaire de home_properties associe le UUID du compte authentifié et celui du logement. La suppression physique du compte supprime ses logements en cascade. La fin de contrat est une date civile. Les états des lieux ont un UUID, un instant UTC et des notes. Le fuseau du logement détermine l'affichage.

| Route | Contrat |
|---|---|
| GET /v1/home/properties | Page de 50 logements. Reprendre avec le paramètre after égal à next. |
| PUT /v1/home/properties/{uuid} | Nom, zone IANA, contractEnd nullable, inspections et version. Une version nulle **au sens numérique (0)** crée un logement. Une modification exige la version lue précédemment. |
| DELETE /v1/home/properties/{uuid}?version=N | Supprime le logement du compte courant à la révision indiquée. |

Une écriture concurrente renvoie HTTP 409. Le planning et les métadonnées sont mis à jour en une seule écriture PostgreSQL. Un logement appartient à un seul compte dans cette version. Les rappels sont propres à l'appareil en mode local. Les API sociales, les messages et les clés E2E ne sont pas utilisés par Home.

## Désactivation

Désactiver HOME_ENABLED sur le serveur et reconstruire le web avec cette option désactivée. La migration est additive. Conserver la table lors du retour à la version précédente pour permettre une réactivation ultérieure.
