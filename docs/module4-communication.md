# Module 4 — Communication et rappels (`safemama.communication`)

Ce document présente l'architecture, les règles métier, les points d'intégration et les endpoints du **Module 4** de l'API **SafeMama.AI**.

---

## 1. Exigences couvertes

| Référence | Exigence | Implémentation |
|---|---|---|
| **PAT-03** | SMS unidirectionnel avant rendez-vous, expéditeur `SafeMama`, **160 caractères max**, GSM-7 sans accents Unicode, plage **08h–19h**, Orange SMS avec secours BBG SMS | `MessageSms`, `SmsContentPolicy`, `TimeWindowGuard`, `OrangeSmsProvider`, `BbgSmsProvider`, `CommunicationGatewayService` |
| **PAT-04** | Appel vocal de confirmation après SMS, plage **09h–18h**, réponse par touche DTMF (`1` = confirmé, `2` = refusé), Plivo, passage en `NON_JOINTE` après tentatives épuisées | `AppelVocal`, `PlivoVoiceCallProvider`, `RappelOrchestratorService`, webhook Plivo |
| **PAT-09 / ENF-15 / ENF-51** | Aucune information médicale sensible (symptôme, diagnostic, résultat) dans les SMS ni les appels (téléphone partagé) | `SmsContentPolicy.verifierConfidentialite(...)` + modèles standardisés neutres |
| **ACC-01** | Appel vocal vers l'accompagnant (soit dès le départ, soit en escalade automatique si la patiente est non joignable), sans donnée médicale | `RappelOrchestratorService.gererPatienteNonJointeEtEscalade(...)` |
| **AGT-08** | Enchaînement strict **SMS puis appel**, appels réservés aux confirmations et alertes critiques, statuts `PROGRAMME / ENVOYE / ECHEC` | `Rappel.rappelParent`, `MotifAppel`, `RappelScheduler` (`@Scheduled`) |
| **ENF-21** | Un envoi en échec n'est **jamais** compté comme envoyé ; conservé et repris automatiquement | `StatutExecutionRappel.ECHEC`, `prochaineTentative`, reprise par `RappelScheduler` |
| **ENF-35** | Interface commune permettant de remplacer ou ajouter un fournisseur SMS/Vocal sans refonte | `SmsProvider` (Stratégie) et `VoiceCallProvider` (Stratégie) |
| **ADM-06 / ENF-19** | Suivi administrateur des envois par état/fournisseur, signalement des pannes et visibilité du basculement Orange → BBG | `IncidentFournisseur`, `CommunicationAdminService`, `AdminCommunicationController` |

---

## 2. Modèle de données & migration Flyway

La migration **`V10__init_communication_rappels.sql`** crée :
1. **`rappels`** — table unique d'héritage JPA (`SINGLE_TABLE`, colonne discriminante `type_rappel` = `SMS` ou `APPEL_VOCAL`) :
   - Classe abstraite `Rappel`
   - Sous-classe `MessageSms` (`expediteur`, `contenu` contraint à `<= 160` caractères en SQL et en Java)
   - Sous-classe `AppelVocal` (`motif_appel`, `script_vocal`, `resultat_appel`, `touche_dtmf`, `accompagnant_nom`, `accompagnant_telephone`, `escalade_effectuee`)
   - Auto-référence `rappel_parent_id` pour chaîner `MessageSms -> AppelVocal (Patiente) -> AppelVocal (Accompagnant)`
2. **`incidents_fournisseurs`** — historique persistant des pannes fournisseurs et basculements de secours.

---

## 3. Architecture des passerelles (`ENF-35`)

```text
RappelOrchestratorService
        │
        ▼
CommunicationGatewayService
   ├── List<SmsProvider> (triée par priorité)
   │      ├── 1. OrangeSmsProvider  (principal — OAuth2 + REST Orange SMS)
   │      └── 2. BbgSmsProvider     (secours automatique — REST BBG SMS)
   └── VoiceCallProvider
          └── PlivoVoiceCallProvider (REST Plivo Voice API)
```

### Modes d'exécution (`safemama.communication.mode`)
- **`mock` (`dev` et `test`)** : simule Orange SMS, BBG SMS et Plivo sans frais télécom. Permet en plus à l'administrateur de simuler une panne Orange/BBG/Plivo pour tester ou démontrer le basculement automatique en direct.
- **`live` (`prod`)** : appelle les véritables APIs REST Orange SMS, BBG SMS et Plivo via Spring `RestClient` (clés injectées uniquement par variables d'environnement ; toute simulation de panne est bloquée).

---

## 4. Intégration avec les autres modules (couplage faible)

- **Module 3 (Rendez-vous, vaccination, ASC) :** implémenter l'interface `@Component` `RendezVousCommunicationCallback` (`onPresenceConfirmee`, `onPresenceRefusee`, `onPatienteNonJointe`). Le Module 4 la détecte automatiquement via `ObjectProvider`.
- **Module 5 (Chatbot & alertes médicales) :** injecter `AlerteCritiqueAppelPort` et appeler `declencherAppelAlerteCritique(...)` dès qu'une alerte de gravité `CRITIQUE` est générée (l'appel vocal part immédiatement même hors plage 09h–18h, sans jamais mentionner de symptôme).

---

## 5. Endpoints API du Module 4

### Opérationnel (`/api/v1/communications`)
| Méthode | Endpoint | Accès | Description |
|---|---|---|---|
| `POST` | `/api/v1/communications/chaines-rappel` | `ADMIN`, `AGENT_SANTE` (son CSPS) | Programmer un SMS suivi d'un appel vocal (+ accompagnant optionnel) |
| `GET` | `/api/v1/communications/rappels` | `ADMIN`, `AGENT_SANTE` (son CSPS) | Lister les rappels paginés (filtres `cspsId`, `statut`, `rendezVousId`) |
| `GET` | `/api/v1/communications/rappels/{id}` | `ADMIN`, `AGENT_SANTE` (son CSPS) | Consulter le détail d'un rappel |
| `POST` | `/api/v1/communications/executer-file` | `ADMIN`, `AGENT_SANTE` | Déclencher immédiatement un cycle du planificateur |
| `POST` | `/api/v1/communications/rappels/{id}/relancer` | `ADMIN`, `AGENT_SANTE` (son CSPS) | Relancer manuellement un rappel en échec ou en attente |
| `POST` | `/api/v1/communications/rappels/{id}/retour-appel` | `ADMIN`, `AGENT_SANTE` (son CSPS) | Enregistrer un retour DTMF (`1`/`2`) ou non-réponse |
| `PATCH` | `/api/v1/communications/rendez-vous/{rendezVousId}/annuler` | `ADMIN`, `AGENT_SANTE` (son CSPS) | Annuler les rappels en attente d'un rendez-vous confirmé/annulé |
| `POST` | `/api/v1/communications/alertes-critiques/appel` | `ADMIN`, `AGENT_SANTE` (son CSPS) | Déclencher un appel vocal d'urgence (Module 5) |
| `POST` | `/api/v1/communications/webhooks/plivo/dtmf` | Webhook (`X-SafeMama-Webhook-Secret`) | Callback Plivo lors d'une saisie DTMF ou fin d'appel |

### Administration (`/api/v1/admin/communications`, réservé `ADMIN`)
| Méthode | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/admin/communications/suivi` | Tableau de bord `ADM-06` : compteurs, fournisseurs, basculements BBG et incidents |
| `PATCH` | `/api/v1/admin/communications/incidents/{id}/resoudre` | Marquer un incident fournisseur comme résolu |
| `POST` | `/api/v1/admin/communications/simulation-panne` | Simuler une panne Orange/BBG/Plivo en `dev`/`test` (refusé en `prod`) |

---

## 6. Scénario de démonstration rapide (Swagger UI, profil `dev`)

1. Se connecter via `POST /api/v1/auth/login` (`+22670000001` / `Admin@2026!`) et cliquer sur **Authorize**.
2. Créer un CSPS via `POST /api/v1/admin/csps` (ex. `CSPS Kalgondin`, `Ouagadougou`).
3. Programmer une chaîne via `POST /api/v1/communications/chaines-rappel`.
4. Activer une panne Orange via `POST /api/v1/admin/communications/simulation-panne` (`ORANGE_SMS`, `panneActive: true`).
5. Déclencher la file via `POST /api/v1/communications/executer-file` : le SMS part automatiquement via **`BBG_SMS`** (`basculementSecours: true`).
6. Vérifier `GET /api/v1/admin/communications/suivi` : l'incident Orange et le basculement BBG sont visibles en temps réel.
7. Saisir `toucheDtmf: "1"` sur l'appel vocal via `POST /api/v1/communications/rappels/{id}/retour-appel` : le résultat passe à **`CONFIRME`**.
