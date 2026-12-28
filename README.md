# SafeMama.AI API

Plateforme REST d'accompagnement organisationnel de la grossesse et du suivi préventif (CPN/PEV).
Stack : Java 21 · Spring Boot 4.2 · Spring Security + JWT (HS256) · Argon2id · PostgreSQL 17 · Flyway · OpenAPI 3.

## Modules applicatifs

| # | Module | Packages |
|---|--------|----------|
| 1 | Socle / Sécurité / Admin | `safemama.security`, `safemama.admin`, `safemama.common` |
| 2 | Patientes & Nourrissons | `safemama.patiente`, `safemama.Entity`, `safemama.Repository` |
| 3 | Suivi CPN/PEV & Exports | `safemama.suivi` (PDF, Excel, calendrier CPN, exports) |
| 4 | Rendez-vous & Visites ASC | `safemama.rendezvous` |
| 5 | Communication SMS/Appels vocaux | `safemama.communication` (Orange/BBG SMS, Plivo Vocal, webhooks DTMF) |
| 6 | Chatbot & Éducation sanitaire | `safemama.chatbot` (Mistral AI, RAG local, coupe-circuit CRITIQUE → appel vocal) |

### Flux inter-modules (Zéro mock en prod)
- **Module 6 → Module 5 :** l'appel vocal d'alerte critique CRITIQUE route via `AlerteCritiqueAppelPort` (implémenté par `RappelOrchestratorService`).
- **Module 4 → Module 3 :** retour vocal DTMF (touche 1/2) déclenche `RendezVousCommunicationCallback` (confirmation / refus / non-jointe) via `RendezVousCommunicationCallbackImpl` (@ConditionalOnMissingBean pour permettre l'injection de test).
- **Module 1 → Module 4 :** statistiques globales via `RendezVousStatistiquesProviderImpl` (provider objet résolu depuis `ObjectProvider`).
- **Module 6 :** JWT réel (`AuthCurrentUserAdapter`), CSPS réels (`CspsCentreSanteAdapter` via `CspsService`), base de connaissances réelle (`LocalBaseConnaissanceAdapter` → `MessageEducatifRepository`).

## Prérequis
- JDK 21 (Temurin recommandé)
- PostgreSQL 17 — installé localement (sans Docker) ou via Docker (optionnel)
- Un compte Mistral AI (Module 6 en prod)
- Docker 24+ : **(optionnel)** — aucunement requis ; l'application tourne directement via le jar Spring Boot (voir « Démarrage rapide (développement) — sans Docker » ci-dessous)

## PostgreSQL — configuration détaillée

SafeMama.AI **ne démarre jamais** sans base PostgreSQL joignable et migrée : Flyway exécute les migrations au démarrage (`ddl-auto: validate` — Hibernate ne crée/modifie rien). La base peut être provisionnée **sans Docker** (recommandé) ou via Docker.

### Option A — PostgreSQL installé localement (sans Docker) — recommandé

Aucune dépendance Docker n'est requise : PostgreSQL 17 se lance directement sur la machine (via gestionnaire de paquets de la distribution, ou via le paquet Debian extractré dans un dossier projet — voir « Cas particulier : sans gestionnaire de paquets » ci-dessous).

```bash
# 1. Démarrer PostgreSQL (service système OU instance locale — voir Options)
#    Exemple via service système (Debian/Ubuntu, service PostgreSQL 17) :
sudo -u postgres psql

# 2. Créer le rôle applicatif (un seul, avec droits limités à sa base)
#    > CREATE ROLE safemama LOGIN PASSWORD '<motDePasseFort>';
#    > CREATE DATABASE safemama_db OWNER safemama;
#    > GRANT CONNECT ON DATABASE safemama_db TO safemama;

# 3. Contrôler que la connexion fonctionne (rôle applicatif, mot de passe dans le prompt)
psql "postgresql://safemama:<motDePasseFort>@localhost:5432/safemama_db" -c "SELECT 1;"
```

<<<<<<< HEAD
=======
```powershell
# Windows (PowerShell) :
& "C:\Program Files\PostgreSQL\15\bin\psql.exe" "postgresql://safemama:Safemama2026!@localhost:5432/safemama_db" -c "SELECT 1;"
```

>>>>>>> 1f5e5883bf34a59da41e635556bdde620798822f
Puis configurer les variables d'environnement (Option A ou B) :

| Variable | Rôle | Défaut |
|----------|------|--------|
| `DB_HOST` | Hôte PostgreSQL | `localhost` |
| `DB_PORT` | Port PostgreSQL | `5433` (profil dev, défaut) / `5432` (prod, défaut) |
| `DB_NAME` | Nom de la base | `safemama_db` |
| `DB_USER` | Rôle applicatif | `safemama` |
| `DB_PASSWORD` | Mot de passe du rôle | (requis en prod) |

> En production, `application-prod.yml` lie `spring.datasource.url` à `jdbc:postgresql://${DB_HOST}:${DB_PORT:5432}/${DB_NAME}` — aucun secret par défaut n'est embarqué.

**Cas particulier — sans gestionnaire de paquets** (ex. conteneur sandbox, CI, hôte minimal) :

1. Télécharger le paquet Debian officiel de PostgreSQL 17 (ex. `postgresql-17_17.12-0+deb13u1_amd64.deb`) et l'extraire (`dpkg-deb -x postgresql-17_*.deb /tmp/pg17`) — aucune installation système.
2. Initialiser les données localement :
   ```bash
   export PATH=/tmp/pg17/usr/lib/postgresql/17/bin:$PATH
   initdb -D /tmp/pgdata -E UTF8 --auth-local=trust --auth-host=scram-sha-256 --pwfile=<(echo "<motDePasseFort>")
   ```
3. Démarrer en arrière-plan (port et socket projetés — le défaut `/var/run/postgresql` n'existe pas en sandbox) :
   ```bash
   pg_ctl -D /tmp/pgdata -l /tmp/pgdata/log.txt -o "-h 127.0.0.1 -p 5433 -k /tmp/pg_socket" start
   ```
4. Créer le rôle et la base **via le socket local** (auth trust) :
   ```bash
   psql -h /tmp/pg_socket -p 5433 -U <superuser-initdb> -d postgres \
     -c "CREATE ROLE safemama LOGIN PASSWORD '<motDePasseFort>';" \
     -c "CREATE DATABASE safemama_db OWNER safemama;"
   ```
5. Configurer l'application pour rejoindre cette instance via `DB_HOST=127.0.0.1`, `DB_PORT=5433` (`application-dev.yml` utilise déjà `5433` par défaut).

### Option B — Docker Compose (alternative)

```bash
# 1. Copier le modèle de configuration et le remplir
cp .env.example .env
#   → DB_PASSWORD : mot de passe fort (openssl rand -base64 24)
#   → JWT_SECRET  : openssl rand -base64 32
#   → comm/communication + MISTRAL_API_KEY : voir "Variables d'environnement" ci-dessous

# 2. Démarrer uniquement la base (démarrage initial)
docker compose up -d db
docker compose ps db    # vérifier que le healthcheck est "healthy"

# 3. (Optionnel) Appliquer les migrations à la main — Flyway les applique automatiquement au boot de l'API
# docker compose exec db psql -U ${DB_USER} -d ${DB_NAME} -c "SELECT version, description FROM flyway_schema_history ORDER BY installed_rank;"

# 4. Démarrer l'application (profil prod)
docker compose up -d api
```

Le healthcheck `pg_isready` côté compose garantit que le service API ne démarre que lorsque PostgreSQL accepte les connexions (`depends_on: condition: service_healthy`).

### Migrations Flyway

- Dossier : `src/main/resources/db/migration` (migrations communes) + `db/migration-vendor/{vendor}` (correctifs spécifiques dialecte — actuellement `postgresql/V9__audit_module1_unicite.sql`, index unique partiel et fonctionnel PostgreSQL).
- Chaîne active (out-of-order activé) : `V1 → V2 → V2_1 → V4 → V6 → V7 → V9 (PostgreSQL) → V10` — 8 migrations. Les migrations vides numérotées `V3`/`V5` ont été supprimées (elles étaient réellement vides ; l'historique Flyway n'a pas de migration appliquée à V3/V5 pour les environnements créés à partir du code actuel).
- **Ne jamais modifier une migration déjà appliquée** : créer une migration corrective du type `V<next>__description.sql` et incrémenter le numéro supérieur à `V10`.
- `application.yml` fige `ddl-auto: validate` : Hibernate valide la base à chaque démarrage et refuse de démarrer si le modèle JPA et le schéma divergent.

### Vérifications post-démarrage

```bash
# 1. API migrée et prête (Swagger désactivé en prod ; l'endpoint renvoie 404 par défaut)
curl -s -o /dev/null -w "%{http_code}\n" https://<host-api>/v3/api-docs

# 2. Bornes d'exécution des migrations (depuis la base — Option A : psql direct ; Option B : docker compose exec)
psql "postgresql://${DB_USER}:<motDePasseFort>@localhost:${DB_PORT:-5432}/${DB_NAME}" -c \
  "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;"
# → les 8 versions attendues (1, 2, 2.1, 4, 6, 7, 9, 10), toutes success = true

# 3. Compte admin fonctionnel — POST /api/v1/auth/login puis GET /api/v1/auth/me
```

## Démarrage rapide (développement) — sans Docker

```bash
# 1. Configuration (aucune dépendance Docker requise)
cp .env.example .env
#   → définir JWT_SECRET (openssl rand -base64 32) et les valeurs de dev

<<<<<<< HEAD
# 2. Base de données PostgreSQL 17 locale — Option A ci-dessus (sans Docker)
#    (ou Option B si vous préférez Docker)
#    → vérifier : psql "postgresql://safemama:<pwd>@localhost:5433/safemama_db" -c "SELECT 1;"
=======
# 2. Base de données PostgreSQL 15+ locale — Option A ci-dessus (sans Docker)
#    → vérifier : psql "postgresql://safemama:Safemama2026!@localhost:5433/safemama_db" -c "SELECT 1;"
>>>>>>> 1f5e5883bf34a59da41e635556bdde620798822f

# 3. Build + tests
export JAVA_HOME=/chemin/vers/jdk21
./mvnw clean verify

# 4. Lancement — directement via le jar (aucune conteneurisation requise)
java -jar target/safemama-api-0.0.1-SNAPSHOT.jar
#    Variables dev attendues (sinon défauts dev) :
<<<<<<< HEAD
#    SPRING_PROFILES_ACTIVE=dev  DB_HOST=localhost  DB_PORT=5433  DB_NAME=safemama_db  DB_USER=safemama  DB_PASSWORD=<pwd>

API: http://localhost:8080/swagger-ui/index.html
=======
#    SPRING_PROFILES_ACTIVE=dev  DB_HOST=localhost  DB_PORT=5433  DB_NAME=safemama_db  DB_USER=safemama  DB_PASSWORD=Safemama2026!
>>>>>>> 1f5e5883bf34a59da41e635556bdde620798822f
```

En développement, le profil `dev` active `BootstrapAdminRunner` (compte admin initial, `BOOTSTRAP_ADMIN_PHONE` / `BOOTSTRAP_ADMIN_PASSWORD`) et utilise les passerelles **mock** (aucun appel réel Orange/BBG/Plivo). Swagger est activé en dev (`GET /swagger-ui.html`).

> **Lancement sans Docker — vérifié** : PostgreSQL 17 lancé localement + `java -jar` (profil dev) sont tous deux fonctionnels. Le healthcheck ne dépend d'aucun healthcheck Docker ; l'API s'auto-vérifie au boot (Flyway + validation JPA) et échoue si la base est injoignable ou non migrée.

## Endpoints (`/api/v1/...`)

<<<<<<< HEAD
Tous les endpoints sont servis sous le préfixe `/api/v1`. L'authentification se fait via `Authorization: Bearer <accessToken>` ; sans token → **401**, avec un rôle insuffisant → **403**. Réponses d'erreur uniformes (format `ApiErrorResponse`) avec `code` / `message` / `fieldErrors`. La documentation interactive Swagger est désactivée en prod (`SWAGGER_ENABLED=false`).

À la racine de l'API, les rejets de route renvoient aussi des codes uniformes : route inconnue → **404** `NOT_FOUND` (« Route introuvable »), verbe non autorisé sur une route existante → **405** `METHOD_NOT_ALLOWED`, `Content-Type` non supporté → **415** `UNSUPPORTED_MEDIA_TYPE`. Les erreurs inattendues → **500** `INTERNAL_ERROR` (toujours journalisées côté serveur, jamais exposées au client).

### Authentification (`AuthController`)

| Méthode | Path | Rôle | Description |
|---------|------|------|-------------|
| `POST` | `/api/v1/auth/login` | Public | Connexion → `accessToken` + `utilisateur` (JWT HS256, 30 min par défaut) |
| `GET` | `/api/v1/auth/me` | Authentifié | Profil de l'utilisateur courant |
| `POST` | `/api/v1/auth/logout` | Authentifié | Révocation de tous les tokens de l'utilisateur (204) |
| `POST` | `/api/v1/auth/change-password` | Authentifié | Changement de mot de passe (204, révocation des anciennes sessions) |

### Patientes & Nourrissons (`PatienteController`, `NourrissonController`) — `AGENT_SANTE`

| Méthode | Path |
|---------|------|
| `POST` | `/api/v1/patientes` |
| `POST` | `/api/v1/patientes/{mereId}/nourrissons` |

### Suivi CPN/PEV & Exports (`DossierSuiviController`, `CalendrierCpnController`, `ConsultationController`, `VaccinationController`) — `AGENT_SANTE`

| Méthode | Path |
|---------|------|
| `POST` | `/api/v1/patientes/{patienteId}/dossier-suivi` |
| `PUT` | `/api/v1/patientes/{patienteId}/dossier-suivi` |
| `GET` | `/api/v1/patientes/{patienteId}/dossier-suivi` |
| `GET` | `/api/v1/patientes/{patienteId}/dossier-suivi/rapport` |
| `GET` | `/api/v1/patientes/{patienteId}/dossier-suivi/export/pdf` |
| `GET` | `/api/v1/patientes/{patienteId}/dossier-suivi/export/excel` |
| `POST` | `/api/v1/suivi/dossiers/{dossierId}/calendrier-cpn/generer` |
| `POST` | `/api/v1/suivi/dossiers/{dossierId}/calendrier-cpn/supplementaires` |
| `POST` | `/api/v1/suivi/dossiers/{dossierId}/consultations` |
| `GET` | `/api/v1/suivi/dossiers/{dossierId}/consultations` |
| `POST` | `/api/v1/suivi/echeances/{echeanceId}/vaccination` |
| `GET` | `/api/v1/suivi/echeances/dossiers/{dossierId}/vaccinations` |
| `GET` | `/api/v1/suivi/echeances/nourrissons/{nourrissonId}/vaccinations` |

### Rendez-vous & Visites ASC (`RendezVousVaccinationAscController`) — `ADMIN` / `AGENT_SANTE` / `ASC`

| Méthode | Path |
|---------|------|
| `POST` | `/api/v1/rendezvous/{id}/confirmer` |
| `GET` | `/api/v1/rendezvous/vaccination/groupe` |
| `POST` | `/api/v1/rendezvous/{id}/rattrapage` |
| `GET` | `/api/v1/rendezvous/asc/non-jointes` |
| `POST` | `/api/v1/rendezvous/asc/transmettre` |
| `POST` | `/api/v1/rendezvous/{id}/bilan` |

### Communication & Rappels (`CommunicationController`, `AdminCommunicationController`)

| Méthode | Path | Rôle |
|---------|------|------|
| `POST` | `/api/v1/communications/chaines-rappel` | `ADMIN` / `AGENT_SANTE` |
| `GET` | `/api/v1/communications/rappels` | `ADMIN` / `AGENT_SANTE` |
| `GET` | `/api/v1/communications/rappels/{id}` | `ADMIN` / `AGENT_SANTE` |
| `POST` | `/api/v1/communications/executer-file` | `ADMIN` / `AGENT_SANTE` |
| `POST` | `/api/v1/communications/rappels/{id}/relancer` | `ADMIN` / `AGENT_SANTE` |
| `POST` | `/api/v1/communications/rappels/{id}/retour-appel` | `ADMIN` / `AGENT_SANTE` |
| `PATCH` | `/api/v1/communications/rendez-vous/{rendezVousId}/annuler` | `ADMIN` / `AGENT_SANTE` |
| `POST` | `/api/v1/communications/alertes-critiques/appel` | `ADMIN` / `AGENT_SANTE` |
| `POST` | `/api/v1/communications/webhooks/plivo/dtmf` | **Public** (secret `X-SafeMama-Webhook-Secret`) |
| `GET` | `/api/v1/admin/communications/suivi` | `ADMIN` |
| `PATCH` | `/api/v1/admin/communications/incidents/{id}/resoudre` | `ADMIN` |
| `POST` | `/api/v1/admin/communications/simulation-panne` | `ADMIN` |

### Chatbot & Éducation sanitaire (`ChatbotController`)

| Méthode | Path | Rôle |
|---------|------|------|
| `POST` | `/api/v1/chatbot/messages` | `PATIENTE` / `AGENT_SANTE` |
| `GET` | `/api/v1/chatbot/historique?sessionId=...` | `PATIENTE` / `ADMIN` |
| `POST` | `/api/v1/chatbot/medecin/rediger-conseil` | `AGENT_SANTE` — **médecin uniquement** (fonction métier « Médecin » ; un agent de santé ordinaire est refusé, 403) |
| `GET` | `/api/v1/chatbot/stats` | `ADMIN` |

### Administration (`AdminCompteController`, `AdminCspsController`, `AdminRegleCalendrierController`, `AdminJournalController`, `AdminStatistiquesController`) — `ADMIN`

| Méthode | Path |
|---------|------|
| `POST` | `/api/v1/admin/comptes` |
| `GET` | `/api/v1/admin/comptes` |
| `GET` | `/api/v1/admin/comptes/{id}` |
| `PUT` | `/api/v1/admin/comptes/{id}` |
| `PATCH` | `/api/v1/admin/comptes/{id}/desactiver` |
| `PATCH` | `/api/v1/admin/comptes/{id}/reactiver` |
| `POST` | `/api/v1/admin/csps` |
| `GET` | `/api/v1/admin/csps` |
| `GET` | `/api/v1/admin/csps/{id}` |
| `PUT` | `/api/v1/admin/csps/{id}` |
| `PATCH` | `/api/v1/admin/csps/{id}/desactiver` |
| `PATCH` | `/api/v1/admin/csps/{id}/reactiver` |
| `PUT` | `/api/v1/admin/regles-calendrier` |
| `GET` | `/api/v1/admin/regles-calendrier/active` |
| `GET` | `/api/v1/admin/regles-calendrier/historique` |
| `GET` | `/api/v1/admin/journaux-acces` |
| `GET` | `/api/v1/admin/statistiques` |

## Variables d'environnement

Consultez `.env.example` pour la liste complète commentée. Variables **critiques en production** (vérifiées au démarrage par `ProdEnvValidatorInitializer` — l'API refuse de démarrer si l'une manque) :

| Variable | Module | Rôle |
|----------|--------|------|
| `DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Commun | Connexion PostgreSQL |
| `JWT_SECRET` (Base64 ≥ 32 octets) | 1 | Signature JWT HS256 |
| `COMMUNICATION_WEBHOOK_SECRET` | 5 | Secret partagé du webhook DTMF |
| `MISTRAL_API_KEY` | 6 | Clé API Mistral (RAG + éditorial médecin) |
| `ORANGE_SMS_CLIENT_ID`, `ORANGE_SMS_CLIENT_SECRET`, `ORANGE_SMS_SENDER_ADDRESS` | 5 | Orange SMS (si `COMMUNICATION_MODE=live`) |
| `BBG_SMS_API_KEY` | 5 | BBG SMS de secours (si live) |
| `PLIVO_AUTH_ID`, `PLIVO_AUTH_TOKEN`, `PLIVO_FROM_NUMBER` | 5 | Appels vocaux Plivo (si live) |

Variables optionnelles (par défaut sensés) : `JWT_EXPIRATION_MINUTES` (30), `MAX_FAILED_LOGIN_ATTEMPTS` (5), `LOCKOUT_DURATION_MINUTES` (15), `CORS_ALLOWED_ORIGINS`, `SERVER_PORT` (8080), `SPRING_PROFILES_ACTIVE` (`dev` par défaut), `SWAGGER_ENABLED` (**false en prod**), `COMMUNICATION_*` avancé (`SCHEDULER_ENABLED`, `SCHEDULER_DELAY_MS`, `MAX_ATTEMPTS`, `RETRY_DELAY_MINUTES`, `CALL_DELAY_MINUTES`), `PLIVO_ANSWER_URL`, `PLIVO_BASE_URL`, `ORANGE_OAUTH_TOKEN_URL`, `BBG_SMS_BASE_URL`, `ORANGE_SMS_BASE_URL`.

## Déploiement en production

1. **Provisionner** PostgreSQL 17 localement (aucun Docker requis — Option A ; Option B si Docker vous convient) et appliquer les migrations (Flyway au démarrage — voir section PostgreSQL). Ne JAMAIS modifier une migration déjà enregistrée — créer une migration corrective `V<next>__description.sql`.
2. **Configuration** : copier `.env.example` en `.env` et remplir chaque valeur réelle. NE JAMAIS utiliser les valeurs par défaut du fichier exemple (`CHANGE_ME_*`).
3. **Build** : `./mvnw clean verify` puis `java -jar target/safemama-api-0.0.1-SNAPSHOT.jar` (profil `prod` via `SPRING_PROFILES_ACTIVE=prod`). Aucun conteneur n'est requis.
4. **Démarrage** : lancer le jar sous un gestionnaire de processus (systemd, supervisord, cron…) avec `SPRING_PROFILES_ACTIVE=prod` et toutes les variables critiques. Le validateur `ProdEnvValidatorInitializer` échoue au démarrage (avant le contexte) si une variable critique manque — aucune dégradation silencieuse, et aucune base non migrée ne reçoit de trafic. `docker compose up -d` reste disponible comme alternative si vous préférez la conteneurisation.
5. **Premier compte admin (provisionnement manuel — unique à l'installation)** :
   Le profil `prod` désactive `BootstrapAdminRunner` — aucun compte administrateur n'est créé automatiquement en production. Le premier admin est créé manuellement, hors applicatif, puis tous les autres via `POST /api/v1/admin/comptes` (réservé `ADMIN`). Procédure :

   ```sql
   -- <hash Argon2id> = hash généré avec Spring Security Argon2PasswordEncoder
   -- (paramètres par défaut — identiques à ceux de l'application)
   INSERT INTO utilisateurs (nom, prenom, numero_telephone, mot_de_passe_hash, role, actif, created_at, updated_at)
   VALUES ('Admin', 'SafeMama', '+22670000001', '<hash Argon2id>', 'ADMIN', TRUE, NOW(), NOW());
   ```

6. **Vérifications post-déploiement** :
   - `GET /v3/api-docs` doit répondre **404** (Swagger désactivé en prod — `SWAGGER_ENABLED=false` par défaut ; ne jamais l'activer en prod).
   - Connexion admin via `POST /api/v1/auth/login`, puis `GET /api/v1/auth/me` (doit renvoyer 200).
   - Tests de santé fonctionnels : chaînage SMS→appel (`POST /api/v1/communications/chaines-rappel` puis `POST /api/v1/communications/executer-file`), webhook DTMF (`POST /api/v1/communications/webhooks/plivo/dtmf` avec l'en-tête `X-SafeMama-Webhook-Secret`), chatbot (`POST /api/v1/chatbot/messages`).

### Fail-safes techniques
- **Erreurs** : toutes les exceptions métier passent par `GlobalExceptionHandler` → format JSON `ApiErrorResponse` uniforme (jamais de stack trace ni de données médicales dans les logs). `server.error.include-stacktrace: never` en prod.
- **Sécurité** : JWT signé HS256, Argon2id, RBAC au niveau URL + méthode (`@PreAuthorize`), cloisonnement par CSPS (anti-IDOR), journalisation des accès en base (`journaux_acces`), journal strict en prod (`safemama: INFO`). En-têtes défensifs OWASP (`Referrer-Policy: no-referrer`).
- **Rappels** : plage horaire stricte (SMS 08h-19h, vocal 09h-18h, fuseau `Africa/Ouagadougou`), règle AGT-08 (HMN SMS avant appel), quota tentatives, bascule Orange → BBG automatique en cas de panne.
- **Chatbot** : coupe-circuit CRITIQUE prioritaire (aucun appel Mistral hors CRITIQUE), CSPS devant récupérer le patient, anonymisation des prompts avant persistance, aucun diagnostic/posologie dans les réponses (`GardeFouService`).

## Structure du projet

```
src/main/java/safemama/
├── admin/          — CSPS, comptes, calendrier, statistiques, journal
├── common/         — ApiErrorResponse, GlobalExceptionHandler, ProdEnvValidatorInitializer, OpenApiConfig, utilitaires
├── communication/  — Module 5 (SMS/appels vocaux)
├── chatbot/        — Module 6 (RAG + coupe-circuit CRITIQUE)
├── integration/    — Adaptateurs inter-modules (AuthCurrentUserAdapter, CspsCentreSanteAdapter)
├── patiente/       — Patientes & nourrissons
├── rendezvous/     — Rendez-vous & Visites ASC (+ callback Module 4)
├── security/       — JWT, RBAC, Admin (Bootstrap de dev UNIQUEMENT)
├── suivi/          — CPN/PEV, calendrier, exports PDF/Excel
├── Entity/, Repository/, config/ — entités JPA partagées et configuration
└── SafemamaApiApplication.java  — point d'entrée
=======
# 4. Lancement — directement via le jar
java -jar target\safemama-api-0.0.1-SNAPSHOT.jar

Acceder a l'API:http://localhost:8080/swagger-ui/index.html
>>>>>>> 1f5e5883bf34a59da41e635556bdde620798822f
```

## Tests et validation

```bash
./mvnw clean verify   # 103 tests : unit + integration (Flyway H2 mode PostgreSQL, JWT réel)
```

103 tests couvrent : sécurité JWT/RBAC/verrouillage, Admin/statistiques/journalisation, chaînage SMS→appel vocal complet (Orange→BBG→Plivo, webhooks DTMF), audit complet Module 6 (chatbot JWT + Flyway + coupe-circuit CRITIQUE réel), exports PDF/Excel, calendrier CPN. La suite complète `./mvnw clean verify` doit passer entièrement verte avant toute mise en production.

---

**Note de conformité** : véritable API production, conçue pour le Burkina Faso. Toute réutilisation ou diffusion de ce dépôt nécessite l'approbation préalable de l'équipe SafeMama.AI.
