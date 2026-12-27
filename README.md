# SafeMama.AI API

Plateforme REST d'accompagnement organisationnel de la grossesse et du suivi préventif (CPN/PEV).
Stack : Java 21 · Spring Boot 4.2 · Spring Security + JWT (HS256) · Argon2id · PostgreSQL 15+ (17 recommandé) · Flyway · OpenAPI 3.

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
- **Module 6 → Module 5 :** l'appel vocal d'alerte critique `CRITIQUE` route via `AlerteCritiqueAppelPort` (implémenté par `RappelOrchestratorService`).
- **Module 5 → Module 4 :** le retour vocal DTMF (touche 1/2) déclenche `RendezVousCommunicationCallback` (confirmation / refus / non-jointe) via `RendezVousCommunicationCallbackImpl` (`@ConditionalOnMissingBean` pour permettre l'injection de test).
- **Module 1 → Module 4 :** statistiques globales via `RendezVousStatistiquesProviderImpl` (provider objet résolu depuis `ObjectProvider`).
- **Module 6 :** JWT réel (`AuthCurrentUserAdapter`), CSPS réels (`CspsCentreSanteAdapter` via `CspsService`), base de connaissances réelle (`LocalBaseConnaissanceAdapter` → `MessageEducatifRepository`).

## Prérequis
- **JDK 21** (Temurin recommandé)
- **PostgreSQL 15+ (17 recommandé)** — installé localement (Linux ou Windows, sans Docker) ou via Docker (optionnel)
- **Un compte Mistral AI** (Module 6 en prod)
- **Docker 24+ : (optionnel)** — aucunement requis ; l'application tourne directement via le jar Spring Boot (voir « Démarrage rapide (développement) — sans Docker » ci-dessous)

## PostgreSQL — configuration détaillée

SafeMama.AI **ne démarre jamais** sans base PostgreSQL joignable et migrée : Flyway exécute les migrations au démarrage (`ddl-auto: validate` — Hibernate ne crée/modifie rien). La base peut être provisionnée **sans Docker** (recommandé) ou via Docker.

### Option A — PostgreSQL installé localement (sans Docker) — recommandé

Aucune dépendance Docker n'est requise : PostgreSQL (15, 16 ou 17) se lance directement sur la machine.

#### 1. Sous Linux (Debian/Ubuntu)
```bash
# Démarrer PostgreSQL et ouvrir le shell administrateur :
sudo -u postgres psql
```

#### 2. Sous Windows (PowerShell ou SQL Shell)
Sur Windows, l'installateur PostgreSQL écoute par défaut sur le port **`5432`** (penser à définir `DB_PORT=5432` en développement, car le profil `dev` utilise `5433` par défaut).

```powershell
# Ouvrir psql (adaptez le numéro de version 15/16/17 si nécessaire) :
& "C:\Program Files\PostgreSQL\15\bin\psql.exe" -U postgres
```

#### 3. Créer le rôle et la base applicative (Linux & Windows)
Dans l'invite `postgres=#`, exécuter :

```sql
CREATE ROLE safemama LOGIN PASSWORD 'Safemama2026!';
CREATE DATABASE safemama_db OWNER safemama;
GRANT CONNECT ON DATABASE safemama_db TO safemama;
\q
```

Contrôler que la connexion fonctionne avec le rôle applicatif :

```bash
# Linux / macOS :
psql "postgresql://safemama:<motDePasseFort>@localhost:5432/safemama_db" -c "SELECT 1;"
```

```powershell
# Windows (PowerShell) :
& "C:\Program Files\PostgreSQL\15\bin\psql.exe" "postgresql://safemama:Safemama2026!@localhost:5432/safemama_db" -c "SELECT 1;"
```

Puis configurer les variables d'environnement (Option A ou B) :

| Variable | Rôle | Défaut |
|----------|------|--------|
| `DB_HOST` | Hôte PostgreSQL | `localhost` |
| `DB_PORT` | Port PostgreSQL | `5433` (profil dev, défaut) / `5432` (prod & défaut Windows) |
| `DB_NAME` | Nom de la base | `safemama_db` |
| `DB_USER` | Rôle applicatif | `safemama` |
| `DB_PASSWORD` | Mot de passe du rôle | (requis en prod) |

> En production, `application-prod.yml` lie `spring.datasource.url` à `jdbc:postgresql://${DB_HOST}:${DB_PORT:5432}/${DB_NAME}` — aucun secret par défaut n'est embarqué.

**Cas particulier Linux — sans gestionnaire de paquets** (ex. conteneur sandbox, CI, hôte minimal) :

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

### Linux / macOS (Bash)
```bash
# 1. Configuration (aucune dépendance Docker requise)
cp .env.example .env
#   → définir JWT_SECRET (openssl rand -base64 32) et les valeurs de dev

# 2. Base de données PostgreSQL 15+ locale — Option A ci-dessus (sans Docker)
#    → vérifier : psql "postgresql://safemama:Safemama2026!@localhost:5433/safemama_db" -c "SELECT 1;"

# 3. Build + tests
export JAVA_HOME=/chemin/vers/jdk21
./mvnw clean verify

# 4. Lancement — directement via le jar (aucune conteneurisation requise)
java -jar target/safemama-api-0.0.1-SNAPSHOT.jar
#    Variables dev attendues (sinon défauts dev) :
#    SPRING_PROFILES_ACTIVE=dev  DB_HOST=localhost  DB_PORT=5433  DB_NAME=safemama_db  DB_USER=safemama  DB_PASSWORD=Safemama2026!
```

### Windows (PowerShell)
```powershell
# 1. Configuration
Copy-Item .env.example .env

# 2. Variables d'environnement de session (port 5432 par défaut sous Windows)
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:DB_HOST = "localhost"
$env:DB_PORT = "5432"
$env:DB_NAME = "safemama_db"
$env:DB_USER = "safemama"
$env:DB_PASSWORD = "Safemama2026!"
$env:JWT_SECRET = "<cleBase64De32OctetsMinimum>"

# 3. Build + tests
.\mvnw.cmd clean verify

# 4. Lancement — directement via le jar
java -jar target\safemama-api-0.0.1-SNAPSHOT.jar

**Acceder a l'API:**http://localhost:8080/swagger-ui/index.html
```

