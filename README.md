# task-manager-devops

[![CI](https://github.com/task-manager-devops-team/task-manager-devops/actions/workflows/ci.yml/badge.svg)](https://github.com/task-manager-devops-team/task-manager-devops/actions/workflows/ci.yml)
[![Quality Gate backend](https://sonarcloud.io/api/project_badges/measure?project=task-manager-devops-team_taskflow-backend&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=task-manager-devops-team_taskflow-backend)
[![Couverture backend](https://sonarcloud.io/api/project_badges/measure?project=task-manager-devops-team_taskflow-backend&metric=coverage)](https://sonarcloud.io/summary/new_code?id=task-manager-devops-team_taskflow-backend)
[![Quality Gate frontend](https://sonarcloud.io/api/project_badges/measure?project=task-manager-devops-team_taskflow-frontend&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=task-manager-devops-team_taskflow-frontend)
[![Couverture frontend](https://sonarcloud.io/api/project_badges/measure?project=task-manager-devops-team_taskflow-frontend&metric=coverage)](https://sonarcloud.io/summary/new_code?id=task-manager-devops-team_taskflow-frontend)

Application de gestion des tâches avec pipeline CI/CD et déploiement automatisé
(Spring Boot, Angular, PostgreSQL, Docker, GitHub Actions).

## Structure du dépôt

- `backend/` : API Spring Boot (Java 21, Maven)
- `frontend/` : application Angular
- `docker/` : Dockerfiles et configuration
- `infra/` : Terraform et Ansible (Infrastructure as Code)
- `.github/workflows/` : pipelines CI/CD
- `deploy/` : Docker Compose de déploiement et script de déploiement avec retour arrière
- `monitoring/` : Prometheus, Alertmanager et Grafana
- `k8s/` : manifestes Kubernetes
- `e2e/` : tests de bout en bout (Playwright)
- `scripts/` : scripts utilitaires

## Prérequis

- Java 21
- Docker
- Node.js 22 (pour le frontend)
- Git

## Lancer le backend en local

1. Démarrer PostgreSQL dans un conteneur :

```bash
docker run -d --name pg-tasks -p 5432:5432 \
  -e POSTGRES_DB=tasks \
  -e POSTGRES_USER=tasks_user \
  -e POSTGRES_PASSWORD=<mot_de_passe> \
  postgres:16
```

Sous PowerShell, remplace le `\` de fin de ligne par un accent grave `` ` ``.
Si le conteneur existe déjà : `docker start pg-tasks`.

2. Définir les variables d'environnement (jamais de mot de passe dans le code).
`DB_PASSWORD` (identique à `POSTGRES_PASSWORD`) et `JWT_SECRET` sont obligatoires,
les autres ont une valeur par défaut :

| Variable | Rôle | Valeur par défaut |
| --- | --- | --- |
| `DB_PASSWORD` | Mot de passe de la base | aucune (obligatoire) |
| `DB_USER` | Utilisateur de la base | `tasks_user` |
| `DB_URL` | URL JDBC de la base | `jdbc:postgresql://localhost:5432/tasks` |
| `JWT_SECRET` | Clé de signature des jetons JWT (32 caractères minimum) | aucune (obligatoire) |
| `FRONTEND_URL` | Adresse du frontend, utilisée dans les liens des mails | `http://localhost:4200` |
| `SPRING_MAIL_HOST` / `SPRING_MAIL_PORT` | Serveur SMTP. Sans lui, les mails sont écrits dans les logs | aucun |
| `REMINDER_CRON` | Fréquence du job de rappel d'échéance (cron Spring, `-` le désactive) | `0 0 * * * *` (toutes les heures) |

Linux / macOS :

```bash
export DB_PASSWORD=<mot_de_passe>
```

PowerShell :

```powershell
$env:DB_PASSWORD = "<mot_de_passe>"
$env:JWT_SECRET = "<au_moins_32_caracteres_aleatoires>"
```

3. Lancer l'application :

```bash
cd backend
./mvnw spring-boot:run
```

4. Vérifier :

- `GET http://localhost:8080/api/health` renvoie `{"status":"ok"}`
- `GET http://localhost:8080/actuator/health` renvoie `"status":"UP"`

## Lancer le frontend en local

Le backend doit tourner sur `http://localhost:8080` (voir plus haut).

```bash
cd frontend
npm ci
npx ng serve
```

Ouvrir `http://localhost:4200`. En développement, l'application appelle l'API sur `http://localhost:8080/api`.

Tests et build du frontend :

```bash
cd frontend
npx ng test --watch=false
npx ng build
```

Image Docker du frontend (Nginx, utilisateur non-root, port 8080) :

```bash
docker build -t taskmanager-ui:local frontend
docker run --rm -p 8081:8080 taskmanager-ui:local
```

Nginx relaie `/api` vers le service `backend` de `docker-compose.yml`.

### Développer le frontend sans backend (faux serveur)

`frontend/mock/mock-api.js` imite l'API sur le port 8080 (données en mémoire, remises à zéro à chaque lancement) :

```bash
cd frontend
node mock/mock-api.js   # terminal 1
npx ng serve            # terminal 2
```

Comptes du faux serveur : `marwa@test.com` (chef de projet) et `wiam@test.com` (membre), mot de passe `Test1234!`.

## Lancer toute l'application avec Docker Compose

PostgreSQL, MailHog (boîte mail de test), backend et frontend démarrent ensemble.

1. Créer le fichier des secrets à partir de l'exemple (le fichier `.env` est ignoré par Git) :

```powershell
Copy-Item .env.example .env
```

2. Ouvrir `.env` et remplacer `DB_PASSWORD` et `JWT_SECRET` (32 caractères minimum).

3. Construire et démarrer :

```bash
docker compose up --build
```

4. Ouvrir `http://localhost:8081` (application) et `http://localhost:8025` (MailHog : les mails envoyés).

- Le **premier compte créé** (« Créer un compte ») devient **chef de projet** ; les suivants sont membres.
- Un membre ajouté par le chef de projet n'a pas encore de mot de passe : il le choisit avec « Mot de passe oublié ».
  Le mail avec le lien arrive dans MailHog.
- Rappels d'échéance : avec Docker Compose, le job tourne **chaque minute** pour la démo. Une tâche non terminée
  dont l'échéance est aujourd'hui ou demain envoie un mail (une seule fois) à son responsable, ou à son créateur
  si elle n'a pas de responsable.
- Arrêter : `docker compose down` (les données restent dans le volume `pgdata` ; `docker compose down -v` les efface).

## Sécurité de l'API

- Authentification par jeton **JWT** signé (HS256), valable 60 minutes, sans session côté serveur.
- Mots de passe chiffrés avec **BCrypt**.
- Routes publiques : `/api/auth/*`, `/api/health`, `/actuator/health` (healthcheck et smoke test).
  Toutes les autres répondent **401** sans jeton valide.
- Rôles : `CHEF_PROJET` et `MEMBRE`. Assigner une tâche, gérer les membres et lire l'historique
  sont réservés au chef de projet (**403** sinon).
- Un membre ne supprime que ses tâches (créées par lui ou qui lui sont assignées) et ses commentaires ;
  le chef de projet peut tout supprimer.
- Visibilité : le chef de projet voit toutes les tâches ; un membre ne voit que les tâches qui lui sont assignées
  (une tâche créée par un membre lui est assignée automatiquement). Le tableau de bord suit la même règle.
- Un compte désactivé ne peut plus se connecter (**403**) et son jeton est refusé tout de suite (**401**).

## Lancer les tests

```bash
cd backend
./mvnw -B verify
```

`verify` lance trois niveaux de vérification :
- **tests `*Test`** (Surefire) : tests unitaires (Mockito) et tests d'intégration Spring sur H2 en mémoire ;
- **tests `*IT`** (Failsafe) : tests d'intégration sur un vrai PostgreSQL 16 démarré par Testcontainers. **Docker doit être lancé** ;
- **couverture JaCoCo** : le build échoue sous 80 % des lignes (rapport : `backend/target/site/jacoco/index.html`).

Frontend (seuils de couverture dans `angular.json`, rapport : `frontend/coverage/taskmanager-ui/index.html`) :

```bash
cd frontend
npx ng test --watch=false --coverage
```

Tests de bout en bout (Playwright), sur l'application lancée avec Docker Compose et le jeu de démo chargé :

```bash
cd e2e
npm ci
npx playwright install chromium
npx playwright test
npx playwright show-report
```

## Règles d'équipe

- `main` est protégé : aucune modification directe, tout passe par une pull request.
- Branches courtes : `feature/xxx`, `fix/xxx`, `docs/xxx`.
- Chaque PR est relue et approuvée par l'autre membre, et la CI doit être verte.
- Commits conventionnels : `feat:`, `fix:`, `ci:`, `docker:`, `docs:`.
- Une issue par tâche, suivie dans le GitHub Project « Taskflow - Backlog ».

## CI/CD

Le workflow `.github/workflows/ci.yml` build et teste le projet à chaque push et chaque pull request.

Le job `frontend` de `ci.yml` installe les dépendances (`npm ci`), audite celles de production (`npm audit`, seuil high), lance les tests puis construit l'application.

Le workflow `.github/workflows/frontend-image.yml` construit l'image du frontend, la scanne avec Trivy (failles HIGH et CRITICAL corrigeables), puis la publie sur `ghcr.io/task-manager-devops-team/taskflow-frontend` avec les tags `sha-<commit>` et `latest` à chaque fusion dans `main`.
## Déploiement continu (CD)

Chaque commit vert sur `main` est déployé automatiquement par le workflow `CD` (`.github/workflows/cd.yml`) sur un runner GitHub auto-hébergé (label `deploy`) :

| Environnement | Application | MailHog | Déclenchement |
|---|---|---|---|
| staging | http://localhost:8181 | http://localhost:8125 | automatique après la CI |
| production | http://localhost:8281 | http://localhost:8225 | après approbation dans GitHub (environnement `production`) |

- Les images déployées sont celles construites et testées par la CI (`ghcr.io/task-manager-devops-team/taskflow-*:sha-<commit>`) : rien n'est reconstruit.
- `deploy/deploy.ps1` lance la version, vérifie `/api/health` et **revient automatiquement à la version précédente** si elle ne répond pas.
- Rollback manuel : *Actions → CD → Run workflow*, choisir l'environnement et la version (`sha-<commit>` ou `1.1.0`).
- Secrets (`DB_PASSWORD`, `JWT_SECRET`) et ports (`APP_PORT`, `MAIL_PORT`) : *Settings → Environments*.

## Supervision (Prometheus, Alertmanager, Grafana)

La supervision ne démarre qu'avec le profil `monitoring` de Docker Compose.

1. Dans `.env`, ajouter `METRICS_TOKEN` (jeton qui protège `/actuator/prometheus`, sans lui l'endpoint répond 401) et `GRAFANA_ADMIN_PASSWORD` (mot de passe de Grafana). Ne jamais les commiter.
2. Démarrer l'application et la supervision :

```powershell
docker compose --profile monitoring up -d --build
```

Adresses :

| Service      | Adresse               | Rôle                                         |
| ------------ | --------------------- | -------------------------------------------- |
| Prometheus   | http://localhost:9090 | Collecte les métriques du backend (toutes les 30 s, conservées 2 jours) |
| Alertmanager | http://localhost:9093 | Gère les alertes envoyées par Prometheus     |
| Grafana      | http://localhost:3000 | Tableau de bord Taskflow (chargé automatiquement), identifiant `admin` |

Ces ports ne sont ouverts que sur `127.0.0.1` (accessibles uniquement depuis la machine).

Alertes définies dans `monitoring/prometheus/alerts.yml` :

| Alerte          | Condition                                  | Durée | Gravité  |
| --------------- | ------------------------------------------ | ----- | -------- |
| `BackendDown`   | Prometheus ne joint plus le backend        | 1 min | critical |
| `ErrorRateHigh` | plus de 5 % de réponses HTTP 5xx           | 2 min | warning  |
| `LatencyP95High`| latence p95 supérieure à 1 seconde         | 5 min | warning  |

Arrêter : `docker compose --profile monitoring down`.

## Infrastructure as Code (Terraform et Ansible)

Le dossier `infra/` décrit l'environnement dans des fichiers : Terraform **crée** l'infrastructure, Ansible la **configure et la lance**. Les images viennent de ghcr.io (celles testées par la CI).

### Terraform (`infra/terraform`)

Crée un réseau, un volume PostgreSQL et 4 conteneurs : base de données, MailHog, backend, frontend. L'application répond sur `http://localhost:8381` et MailHog sur `http://localhost:8325` (variables `app_port` et `mail_port`).

Pour déployer une autre version : `-var "image_tag=sha-<commit>"`. Supprimer tout : `terraform destroy`.
Les secrets peuvent aussi être mis dans `terraform.tfvars`. Ce fichier et `terraform.tfstate` sont ignorés par Git.

### Ansible (`infra/ansible`)

Le playbook génère les secrets (une seule fois, dans `infra/ansible/generated/`, ignoré par Git), écrit le fichier `.env`, lance `deploy/docker-compose.deploy.yml`, puis attend que `/api/health` réponde. L'application est sur `http://localhost:8481` et MailHog sur `http://localhost:8425`. Ansible s'utilise sous Linux ou WSL.

Relancer le playbook ne change rien si tout est déjà conforme.