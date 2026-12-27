# SafeMama.AI - Backend API (`safemama-api`)

API REST backend de la plateforme **SafeMama.AI** (accompagnement organisationnel du suivi de grossesse et du suivi préventif).  
> **Important :** la plateforme a une vocation strictement organisationnelle et informative (aucun diagnostic ni prescription médicale).

---

## 1. Stack technique

- **Langage :** Java 21 (LTS)
- **Framework :** Spring Boot 4.2.1 (Spring Framework 7, Spring Security 7, Jackson 3)
- **Base de données :** PostgreSQL 17 (Docker en `dev`, PostgreSQL managé en `prod`, H2 `MODE=PostgreSQL` en `test`)
- **Migrations SQL :** Flyway (`src/main/resources/db/migration/`)
- **Sécurité :** JWT HS256 (Nimbus), hachage des mots de passe **Argon2id**, RBAC (`@PreAuthorize`), révocation immédiate par `tokenVersion`, anti-brute-force, journal des accès
- **Documentation API :** OpenAPI 3 / Swagger UI (`springdoc-openapi` 3.2)
- **Intégration continue :** GitHub Actions (`.github/workflows/ci.yml`)

---

## 2. Architecture modulaire

Chaque module métier possède son propre package sous `safemama/` avec les couches standard (`controller`, `service`, `repository`, `entity`, `dto`, `mapper`, `exception`) :

```text
src/main/java/safemama/
├── common/        # Socle transversal : ApiErrorResponse, ApiException, GlobalExceptionHandler, Swagger, PhoneNumberUtils (+226)
├── security/      # Entité commune Utilisateur, Role, JournalAcces, JWT, Argon2id, RBAC, /api/v1/auth/*
├── admin/         # Administration : CSPS, Comptes, Règles calendrier versionnées, Statistiques, Journal d'accès
└── communication/ # Module 4 : Rappel (abstraite), MessageSms, AppelVocal, @Scheduled, Orange SMS / BBG SMS / Plivo
```

Les autres modules de l'équipe suivent exactement la même convention sous `safemama/` (ex. `patiente`, `rendezvous`, `chatbot`).

### Points d'intégration fournis par le Module 1 aux autres modules
- **Utilisateur connecté & anti-IDOR/BOLA :** injecter `@AuthenticationPrincipal AuthenticatedUser currentUser` dans vos contrôleurs et utiliser `currentUser.canAccessCsps(targetCspsId)`.
- **Exceptions métier uniformes :** lever `ResourceNotFoundException` (`404`), `ConflictException` (`409`), `BusinessException` (`400`), `ForbiddenAccessException` (`403`) ou hériter de `ApiException`.
- **Normalisation téléphone Burkina Faso :** `PhoneNumberUtils.normalize(phone)` → format unique `+226XXXXXXXX`.
- **Protocole calendrier actif (Module 2) :** injecter `RegleCalendrierService` et appeler `consulterRegleActive()`.
- **Statistiques rendez-vous (Module 3) :** implémenter l'interface `@Component` `StatistiquesRendezVousProvider` ; elle sera branchée automatiquement sur `GET /api/v1/admin/statistiques`.
- **Confirmation vocale / non-jointe (Module 3 ↔ Module 4) :** implémenter l'interface `@Component` `RendezVousCommunicationCallback` pour recevoir automatiquement les confirmations DTMF (`1`/`2`) et les passages en `NON_JOINTE`.
- **Appel sur alerte critique (Module 5 → Module 4) :** injecter `AlerteCritiqueAppelPort` pour déclencher immédiatement un appel vocal sans donnée médicale lors d'une urgence critique.

> Documentation détaillée du Module 4 : voir [docs/module4-communication.md](docs/module4-communication.md).

---

## 3. Démarrage rapide en local (profil `dev`)

### Prérequis
- Java 21 (JDK)
- Docker & Docker Compose

### Étapes
1. **Démarrer PostgreSQL (port `5433` par défaut) :**
   ```bash
   docker compose up -d
   docker compose ps
   ```
2. **Lancer l'API :**
   - Windows (PowerShell) : `.\mvnw.cmd spring-boot:run`
   - Linux / macOS : `./mvnw spring-boot:run`
3. **Ouvrir Swagger UI :**  
   http://localhost:8080/swagger-ui.html

### Compte administrateur initial (`dev` uniquement)
Créé automatiquement au premier démarrage **uniquement lorsque `SPRING_PROFILES_ACTIVE=dev`** si aucun admin n'existe (désactivé en `test` et `prod`).  
> **Sécurité :** ne jamais réutiliser les identifiants ni la clé JWT de secours du profil `dev` dans un environnement partagé ou en production. Voir `.env.example` pour la configuration par variables d'environnement.
- **Téléphone par défaut (dev local) :** `+22670000001` *(surchargeable via `BOOTSTRAP_ADMIN_PHONE`)*
- **Mot de passe par défaut (dev local) :** `Admin@2026!` *(surchargeable via `BOOTSTRAP_ADMIN_PASSWORD`)*

---

## 4. Tests automatisés (profil `test`)

Les tests utilisent **H2 en mémoire (mode PostgreSQL)** et jouent les vraies migrations **Flyway** :
- Windows : `.\mvnw.cmd test` *(ou `.\mvnw.cmd verify` pour inclure le packaging)*
- Linux / macOS : `./mvnw test`

---

## 5. Endpoints du Module 1

### Authentification (`/api/v1/auth`)
| Méthode | Endpoint | Accès | Description |
|---|---|---|---|
| `POST` | `/api/v1/auth/login` | Public | Connexion (téléphone `+226` ou e-mail) → JWT Bearer |
| `GET` | `/api/v1/auth/me` | Authentifié | Profil de l'utilisateur connecté |
| `POST` | `/api/v1/auth/logout` | Authentifié | Déconnexion + révocation immédiate des sessions |
| `POST` | `/api/v1/auth/change-password` | Authentifié | Changement de mot de passe (Argon2id) + révocation |

### Administration (`/api/v1/admin`, réservé au rôle `ADMIN`)
| Méthode | Endpoint | Description |
|---|---|---|
| `GET / POST` | `/api/v1/admin/csps` | Lister / Créer un CSPS (contrôle de doublon `nom + localite`) |
| `GET / PUT` | `/api/v1/admin/csps/{id}` | Consulter / Modifier un CSPS |
| `PATCH` | `/api/v1/admin/csps/{id}/desactiver` | Désactiver un CSPS sans supprimer l'historique |
| `PATCH` | `/api/v1/admin/csps/{id}/reactiver` | Réactiver un CSPS précédemment désactivé |
| `GET / POST` | `/api/v1/admin/comptes` | Lister (filtres `role`, `cspsId`) / Créer un compte |
| `GET / PUT` | `/api/v1/admin/comptes/{id}` | Consulter / Modifier un compte |
| `PATCH` | `/api/v1/admin/comptes/{id}/desactiver` | Désactiver un compte + révocation immédiate JWT |
| `PATCH` | `/api/v1/admin/comptes/{id}/reactiver` | Réactiver un compte |
| `GET` | `/api/v1/admin/regles-calendrier/active` | Consulter la version active des règles du calendrier |
| `GET` | `/api/v1/admin/regles-calendrier/historique` | Historique complet des versions |
| `PUT` | `/api/v1/admin/regles-calendrier` | Publier une nouvelle version (`v+1`) des règles |
| `GET` | `/api/v1/admin/statistiques` | Statistiques agrégées anonymisées (filtres `cspsId`, `debut`, `fin`) |
| `GET` | `/api/v1/admin/journaux-acces` | Journal des accès et actions d'administration (paginé) |
| `GET` | `/api/v1/admin/communications/suivi` | Suivi des envois SMS/Appels, pannes et basculements Orange → BBG (`ADM-06`) |
| `PATCH` | `/api/v1/admin/communications/incidents/{id}/resoudre` | Marquer un incident fournisseur comme résolu |
| `POST` | `/api/v1/admin/communications/simulation-panne` | Simuler une panne fournisseur en `dev`/`test` *(interdit en `prod`)* |

### Communication & Rappels — Module 4 (`/api/v1/communications`)
| Méthode | Endpoint | Accès | Description |
|---|---|---|---|
| `POST` | `/api/v1/communications/chaines-rappel` | `ADMIN`, `AGENT_SANTE` | Programmer SMS (`08h-19h`, 160 car. GSM-7) puis appel (`09h-18h`) |
| `GET` | `/api/v1/communications/rappels` | `ADMIN`, `AGENT_SANTE` | Lister les rappels paginés (cloisonnés par CSPS) |
| `GET` | `/api/v1/communications/rappels/{id}` | `ADMIN`, `AGENT_SANTE` | Consulter un rappel |
| `POST` | `/api/v1/communications/executer-file` | `ADMIN`, `AGENT_SANTE` | Exécuter un cycle du planificateur |
| `POST` | `/api/v1/communications/rappels/{id}/relancer` | `ADMIN`, `AGENT_SANTE` | Relancer un rappel en échec ou en attente |
| `POST` | `/api/v1/communications/rappels/{id}/retour-appel` | `ADMIN`, `AGENT_SANTE` | Enregistrer un retour DTMF (`1`/`2`) ou non-réponse |
| `PATCH` | `/api/v1/communications/rendez-vous/{rendezVousId}/annuler` | `ADMIN`, `AGENT_SANTE` | Annuler les rappels en attente d'un rendez-vous |
| `POST` | `/api/v1/communications/alertes-critiques/appel` | `ADMIN`, `AGENT_SANTE` | Déclencher un appel vocal d'urgence critique (Module 5) |
| `POST` | `/api/v1/communications/webhooks/plivo/dtmf` | Secret `X-SafeMama-Webhook-Secret` | Webhook Plivo de retour DTMF / non-réponse |

---

## 6. Migrations Flyway et historique

- Les scripts communs sont placés dans `src/main/resources/db/migration/`.
- Les contraintes spécifiques au moteur SQL sont séparées via `{vendor}` :
  - `db/migration-vendor/postgresql/V9__audit_module1_unicite.sql` (index unique partiel `WHERE actif = TRUE` sur `regles_calendrier` + index unique fonctionnel insensible à la casse sur `csps`).
  - `db/migration-vendor/h2/V9__audit_module1_unicite.sql` (équivalent exact pour la suite de tests H2/CI).
- **Règle Flyway :** ne jamais supprimer ni modifier une migration déjà enregistrée (y compris d'éventuels scripts historiques vides comme `V3` ou `V5` sur d'autres branches) afin de ne pas casser les checksums des bases existantes ; toute évolution passe par une nouvelle migration numérotée.

---

## 7. Déploiement en production (profil `prod`)

> **Vérification obligatoire avant mise en ligne :** confirmer que `SPRING_PROFILES_ACTIVE=prod` est bien défini afin que le bootstrap administrateur et Swagger soient désactivés et que `JWT_SECRET` soit exigé par variable d'environnement (voir `.env.example`).

1. **Compiler le livrable JAR :**
   ```bash
   ./mvnw clean package
   ```
2. **Générer une clé secrète JWT cryptographique (au moins 256 bits en Base64) :**
   ```bash
   openssl rand -base64 32
   ```
3. **Variables d'environnement obligatoires en `prod` :**
   - `SPRING_PROFILES_ACTIVE=prod`
   - `DB_HOST`, `DB_PORT` *(défaut `5432`)*, `DB_NAME`, `DB_USER`, `DB_PASSWORD`
   - `JWT_SECRET` *(clé Base64 >= 32 octets, obligatoire)*
   - Optionnelles : `SERVER_PORT` *(défaut `8080`)*, `JWT_EXPIRATION_MINUTES` *(défaut `30`)*, `CORS_ALLOWED_ORIGINS` *(URLs du frontend Angular)*, `SWAGGER_ENABLED` *(défaut `false` en prod)*
4. **Lancer le serveur :**
   ```bash
   java -jar target/safemama-api-0.0.1-SNAPSHOT.jar
   ```

---

## 8. Workflow Git de l'équipe

- Ne jamais pousser directement sur `main`.
- Créer une branche par fonctionnalité depuis `develop` (ou `main`) : `git checkout -b feature/<nom>`.
- Ouvrir une **Pull Request** et vérifier que le pipeline **CI - SafeMama API** est au vert  avant la relecture par un pair.