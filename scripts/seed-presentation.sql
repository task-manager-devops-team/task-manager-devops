-- =====================================================================
-- Taskflow : données de PRÉSENTATION (démo devant le jury)
--
-- 12 membres, 5 projets, 8 catégories, 40 tâches, des commentaires et l'historique.
-- Les dates sont calculées à partir d'aujourd'hui (CURRENT_DATE) : le script reste valable
-- n'importe quel jour (tâches en retard, dues demain, à venir, terminées, archivées).
--
-- ATTENTION : le script VIDE d'abord toutes les tables de l'application (comptes compris).
-- Les données restent ensuite dans le volume Docker de la base, même après un redémarrage du PC
-- (ne jamais lancer "docker compose down -v", qui supprime le volume).
--
-- Comptes (mot de passe : Test1234!)
--   marwa@test.com   Marwa Laamarti   CHEF_PROJET
--   wiam@test.com    Wiam El Hachami  CHEF_PROJET
--   sara, youssef, lina, omar, salma, thomas, nadia, hugo @test.com   MEMBRE
--   ines@test.com    Inès Martin      MEMBRE  désactivée (connexion refusée)
--   karim@test.com   Karim Haddad     MEMBRE  invité, sans mot de passe (« Mot de passe oublié »)
--
-- Lancement sur la production locale (http://localhost:8281), depuis la racine du projet :
--   docker cp scripts/seed-presentation.sql taskflow-prod-db-1:/tmp/seed-presentation.sql
--   docker exec taskflow-prod-db-1 psql -U tasks_user -d tasks -v ON_ERROR_STOP=1 -f /tmp/seed-presentation.sql
-- =====================================================================

BEGIN;

-- 1. On repart de zéro (l'historique Flyway n'est pas touché)
TRUNCATE TABLE task_comments, task_history, task_categories, tasks,
               categories, projects, password_reset_tokens, users
    RESTART IDENTITY CASCADE;

-- 2. Membres (hash BCrypt de « Test1234! »)
INSERT INTO users (name, email, password_hash, role, active)
SELECT v.name, v.email,
       CASE WHEN v.invited THEN NULL
            ELSE '$2a$10$Og0Md2Oz0ywFIYqiZ3LCCu9JAiFchhydY59diDDlNIw1hPZ1aMtA6' END,
       v.role, v.active
FROM (VALUES
    ('Marwa Laamarti',    'marwa@test.com',   'CHEF_PROJET', TRUE,  FALSE),
    ('Wiam El Hachami',   'wiam@test.com',    'CHEF_PROJET', TRUE,  FALSE),
    ('Sara Benali',       'sara@test.com',    'MEMBRE',      TRUE,  FALSE),
    ('Youssef El Amrani', 'youssef@test.com', 'MEMBRE',      TRUE,  FALSE),
    ('Lina Moreau',       'lina@test.com',    'MEMBRE',      TRUE,  FALSE),
    ('Omar Tazi',         'omar@test.com',    'MEMBRE',      TRUE,  FALSE),
    ('Salma Idrissi',     'salma@test.com',   'MEMBRE',      TRUE,  FALSE),
    ('Thomas Petit',      'thomas@test.com',  'MEMBRE',      TRUE,  FALSE),
    ('Nadia Cherkaoui',   'nadia@test.com',   'MEMBRE',      TRUE,  FALSE),
    ('Hugo Lambert',      'hugo@test.com',    'MEMBRE',      TRUE,  FALSE),
    ('Inès Martin',       'ines@test.com',    'MEMBRE',      FALSE, FALSE),
    ('Karim Haddad',      'karim@test.com',   'MEMBRE',      TRUE,  TRUE)
) AS v(name, email, role, active, invited);

-- 3. Projets
INSERT INTO projects (name, description) VALUES
    ('Application Taskflow',          'Nouvelles fonctionnalités et corrections de l''application web de gestion des tâches'),
    ('Pipeline CI/CD',                'Build, tests, qualité (SonarQube), scan de sécurité (Trivy) et publication des images'),
    ('Infrastructure et supervision', 'Terraform, Ansible, Kubernetes, Prometheus, Alertmanager et Grafana'),
    ('Boutique en ligne BioMarché',   'Site e-commerce pour un client : catalogue, panier, paiement et commandes'),
    ('Soutenance',                    'Préparation du rapport, des slides et de la démonstration finale');

-- 4. Catégories colorées
INSERT INTO categories (name, color) VALUES
    ('Bug',           '#d32f2f'),
    ('Documentation', '#1565c0'),
    ('DevOps',        '#7b3fa0'),
    ('Frontend',      '#2e7d32'),
    ('Backend',       '#ef6c00'),
    ('Sécurité',      '#455a64'),
    ('Tests',         '#00838f'),
    ('Design',        '#c2185b');

-- 5. Tâches
--    due_in = échéance dans N jours (négatif = en retard, NULL = pas d'échéance)
--    age    = tâche créée il y a N jours ; cats = catégories séparées par des virgules
CREATE TEMP TABLE seed_tasks ON COMMIT DROP AS
SELECT * FROM (VALUES
    -- Application Taskflow
    (1,  'Filtrer les tâches par projet et par catégorie', 'Filtres combinables dans la liste des tâches, conservés dans l''URL', 'HIGH', 3, 'IN_PROGRESS', FALSE, 'sara@test.com', 'marwa@test.com', 'Application Taskflow', 6, 'Frontend'),
    (2,  'Page des commentaires d''une tâche', 'Afficher, publier et supprimer les commentaires', 'MEDIUM', -3, 'DONE', FALSE, 'sara@test.com', 'marwa@test.com', 'Application Taskflow', 14, 'Frontend,Backend'),
    (3,  'Rappel par e-mail avant l''échéance', 'Envoyer un rappel au responsable la veille de l''échéance', 'HIGH', -5, 'DONE', FALSE, 'wiam@test.com', 'marwa@test.com', 'Application Taskflow', 16, 'Backend'),
    (4,  'Historique des modifications', 'Tracer création, statut, affectation, archivage et suppression', 'MEDIUM', -8, 'DONE', FALSE, 'youssef@test.com', 'marwa@test.com', 'Application Taskflow', 20, 'Backend'),
    (5,  'Corriger l''affichage mobile du menu', 'Le menu latéral cache le contenu sous 600 px', 'MEDIUM', 2, 'TODO', FALSE, 'lina@test.com', 'marwa@test.com', 'Application Taskflow', 3, 'Bug,Frontend'),
    (6,  'Export des tâches en CSV', 'Bouton d''export dans la liste des tâches', 'LOW', 10, 'TODO', FALSE, 'omar@test.com', 'marwa@test.com', 'Application Taskflow', 2, 'Frontend,Backend'),
    (7,  'Mode sombre', 'Thème sombre selon la préférence du système', 'LOW', NULL, 'TODO', FALSE, NULL, 'lina@test.com', 'Application Taskflow', 1, 'Design,Frontend'),
    (8,  'Pagination de la liste des tâches', 'Charger les tâches par pages de 20', 'MEDIUM', 5, 'IN_PROGRESS', FALSE, 'omar@test.com', 'wiam@test.com', 'Application Taskflow', 4, 'Backend,Frontend'),
    (9,  'Message clair quand la session expire', 'Rediriger vers la connexion avec un message explicite', 'MEDIUM', 1, 'IN_PROGRESS', FALSE, 'thomas@test.com', 'marwa@test.com', 'Application Taskflow', 5, 'Bug,Frontend'),
    (10, 'Tests unitaires du service des projets', 'Cas du nom en double et de la suppression d''un projet', 'MEDIUM', 4, 'TODO', FALSE, 'salma@test.com', 'wiam@test.com', 'Application Taskflow', 2, 'Tests,Backend'),
    -- Pipeline CI/CD
    (11, 'Analyse SonarQube Cloud bloquante', 'Quality Gate obligatoire sur chaque pull request', 'HIGH', -6, 'DONE', FALSE, 'marwa@test.com', 'marwa@test.com', 'Pipeline CI/CD', 15, 'DevOps'),
    (12, 'Scan Trivy des images Docker', 'Bloquer les vulnérabilités HIGH et CRITICAL', 'HIGH', -7, 'DONE', FALSE, 'wiam@test.com', 'wiam@test.com', 'Pipeline CI/CD', 15, 'DevOps,Sécurité'),
    (13, 'Linter ESLint dans la CI', 'Le build échoue si le code ne respecte pas les règles', 'MEDIUM', -4, 'DONE', FALSE, 'marwa@test.com', 'marwa@test.com', 'Pipeline CI/CD', 10, 'DevOps,Frontend'),
    (14, 'Checkstyle sur le backend', 'Règles de style Java vérifiées à chaque build', 'MEDIUM', -4, 'DONE', FALSE, 'wiam@test.com', 'wiam@test.com', 'Pipeline CI/CD', 10, 'DevOps,Backend'),
    (15, 'Tests E2E Playwright sur staging', 'Valider staging avant la mise en production', 'HIGH', -1, 'DONE', FALSE, 'marwa@test.com', 'marwa@test.com', 'Pipeline CI/CD', 4, 'Tests,DevOps'),
    (16, 'Réduire la durée du pipeline', 'Cache Maven et npm, jobs en parallèle', 'MEDIUM', 6, 'IN_PROGRESS', FALSE, 'youssef@test.com', 'marwa@test.com', 'Pipeline CI/CD', 3, 'DevOps'),
    (17, 'Notifier l''équipe quand la CI échoue', 'Message automatique sur le canal de l''équipe', 'LOW', 12, 'TODO', FALSE, 'hugo@test.com', 'wiam@test.com', 'Pipeline CI/CD', 1, 'DevOps'),
    (18, 'Mettre à jour les actions GitHub', 'Passer aux dernières versions majeures des actions', 'LOW', 8, 'TODO', FALSE, NULL, 'wiam@test.com', 'Pipeline CI/CD', 2, 'DevOps,Sécurité'),
    -- Infrastructure et supervision
    (19, 'Stack Prometheus et Alertmanager', 'Collecter les métriques du backend et envoyer les alertes', 'HIGH', -3, 'DONE', FALSE, 'wiam@test.com', 'wiam@test.com', 'Infrastructure et supervision', 8, 'DevOps'),
    (20, 'Tableau de bord Grafana', 'Requêtes, erreurs 5xx, latence p95 et mémoire JVM', 'MEDIUM', -2, 'DONE', FALSE, 'wiam@test.com', 'wiam@test.com', 'Infrastructure et supervision', 6, 'DevOps,Design'),
    (21, 'Environnement Terraform', 'Réseau, volume et conteneurs décrits en code', 'MEDIUM', -2, 'DONE', FALSE, 'marwa@test.com', 'marwa@test.com', 'Infrastructure et supervision', 6, 'DevOps'),
    (22, 'Playbook Ansible idempotent', 'Relancer le playbook ne change rien si tout est conforme', 'MEDIUM', -1, 'DONE', FALSE, 'marwa@test.com', 'marwa@test.com', 'Infrastructure et supervision', 5, 'DevOps'),
    (23, 'Déploiement Kubernetes sur Minikube', 'Manifestes durcis : securityContext et système de fichiers en lecture seule', 'HIGH', 0, 'IN_PROGRESS', FALSE, 'wiam@test.com', 'wiam@test.com', 'Infrastructure et supervision', 4, 'DevOps,Sécurité'),
    (24, 'Sauvegarde quotidienne de la base', 'pg_dump planifié et conservation sur 7 jours', 'HIGH', -2, 'IN_PROGRESS', FALSE, 'youssef@test.com', 'marwa@test.com', 'Infrastructure et supervision', 7, 'DevOps'),
    (25, 'Alerte si l''espace disque est faible', 'Nouvelle règle Prometheus au-delà de 80 %', 'LOW', 9, 'TODO', FALSE, 'karim@test.com', 'wiam@test.com', 'Infrastructure et supervision', 1, 'DevOps'),
    -- Boutique en ligne BioMarché
    (26, 'Maquettes du catalogue produits', 'Pages liste et détail, version mobile comprise', 'MEDIUM', -9, 'DONE', FALSE, 'nadia@test.com', 'wiam@test.com', 'Boutique en ligne BioMarché', 18, 'Design'),
    (27, 'Panier et calcul du total', 'Ajout, suppression, quantités et frais de livraison', 'HIGH', 1, 'IN_PROGRESS', FALSE, 'thomas@test.com', 'wiam@test.com', 'Boutique en ligne BioMarché', 9, 'Frontend,Backend'),
    (28, 'Paiement en ligne sécurisé', 'Intégration du prestataire de paiement en mode test', 'HIGH', 7, 'TODO', FALSE, 'omar@test.com', 'wiam@test.com', 'Boutique en ligne BioMarché', 5, 'Backend,Sécurité'),
    (29, 'Recherche de produits', 'Recherche par nom et filtre par catégorie', 'MEDIUM', 4, 'IN_PROGRESS', FALSE, 'salma@test.com', 'wiam@test.com', 'Boutique en ligne BioMarché', 6, 'Frontend'),
    (30, 'Erreur 500 à la validation de commande', 'Se produit quand le panier contient un produit supprimé', 'HIGH', -1, 'TODO', FALSE, 'hugo@test.com', 'wiam@test.com', 'Boutique en ligne BioMarché', 2, 'Bug,Backend'),
    (31, 'Textes des pages légales', 'CGV, mentions légales et politique de confidentialité', 'LOW', 14, 'TODO', FALSE, NULL, 'nadia@test.com', 'Boutique en ligne BioMarché', 1, 'Documentation'),
    (32, 'Optimiser les images du catalogue', 'Format WebP et chargement différé', 'LOW', 11, 'TODO', FALSE, 'nadia@test.com', 'nadia@test.com', 'Boutique en ligne BioMarché', 2, 'Frontend,Design'),
    -- Soutenance
    (33, 'Rédiger le rapport DevOps', 'CI, CD, Infrastructure as Code, supervision, Kubernetes et métriques DORA', 'HIGH', 2, 'IN_PROGRESS', FALSE, 'marwa@test.com', 'marwa@test.com', 'Soutenance', 5, 'Documentation'),
    (34, 'Préparer les slides', 'Architecture, démonstration et retours d''expérience', 'HIGH', 1, 'IN_PROGRESS', FALSE, 'wiam@test.com', 'marwa@test.com', 'Soutenance', 3, 'Documentation,Design'),
    (35, 'Répéter la démo', 'Connexion, tâches, pipeline CI/CD, rollback et Grafana', 'HIGH', 1, 'TODO', FALSE, 'marwa@test.com', 'wiam@test.com', 'Soutenance', 2, 'Documentation'),
    (36, 'Calculer les métriques DORA', 'Fréquence de déploiement, délai, taux d''échec et temps de restauration', 'MEDIUM', 2, 'TODO', FALSE, 'wiam@test.com', 'marwa@test.com', 'Soutenance', 1, 'DevOps,Documentation'),
    -- Archives
    (37, 'Configurer le healthcheck PostgreSQL', 'pg_isready dans docker-compose.yml', 'MEDIUM', -20, 'DONE', TRUE, 'youssef@test.com', 'marwa@test.com', 'Pipeline CI/CD', 25, 'DevOps'),
    (38, 'Maquette du tableau de bord', 'Cartes de statistiques et graphiques', 'LOW', -22, 'DONE', TRUE, 'ines@test.com', 'marwa@test.com', 'Application Taskflow', 28, 'Design,Frontend'),
    (39, 'Page de connexion', 'Formulaire, validation et message d''erreur', 'MEDIUM', -24, 'DONE', TRUE, 'sara@test.com', 'marwa@test.com', 'Application Taskflow', 30, 'Frontend'),
    (40, 'Corriger le 403 CORS derrière Nginx', 'proxy_set_header Host $http_host', 'HIGH', -12, 'DONE', TRUE, 'marwa@test.com', 'marwa@test.com', 'Application Taskflow', 13, 'Bug,DevOps')
) AS v(ord, title, description, priority, due_in, status, archived, assignee, creator, project, age, cats);

INSERT INTO tasks (title, description, priority, due_date, status, archived,
                   assignee_id, created_by_id, project_id, created_at)
SELECT s.title, s.description, s.priority, CURRENT_DATE + s.due_in, s.status, s.archived,
       a.id, c.id, p.id,
       now() - make_interval(days => s.age) - make_interval(mins => s.ord * 7)
FROM seed_tasks s
LEFT JOIN users a    ON a.email = s.assignee
LEFT JOIN users c    ON c.email = s.creator
LEFT JOIN projects p ON p.name  = s.project
ORDER BY s.ord;

-- 6. Catégories des tâches
INSERT INTO task_categories (task_id, category_id)
SELECT t.id, cat.id
FROM seed_tasks s
CROSS JOIN LATERAL unnest(string_to_array(s.cats, ',')) AS x(name)
JOIN tasks t        ON t.title  = s.title
JOIN categories cat ON cat.name = x.name;

-- 7. Commentaires (hours_ago = il y a combien d'heures)
INSERT INTO task_comments (task_id, author_id, author_name, content, created_at)
SELECT t.id, u.id, u.name, v.content, now() - make_interval(hours => v.hours_ago)
FROM (VALUES
    ('Filtrer les tâches par projet et par catégorie', 'sara@test.com',    'Le filtre par projet fonctionne, je termine celui par catégorie.', 20),
    ('Filtrer les tâches par projet et par catégorie', 'marwa@test.com',   'Pense à garder les filtres dans l''URL pour pouvoir partager la vue.', 18),
    ('Panier et calcul du total',                      'thomas@test.com',  'La livraison est offerte à partir de 50 €, c''est bien ça ?', 30),
    ('Panier et calcul du total',                      'wiam@test.com',    'Oui, 50 € TTC. Ajoute un test pour la valeur limite.', 28),
    ('Panier et calcul du total',                      'thomas@test.com',  'C''est fait, il reste l''affichage sur mobile.', 4),
    ('Erreur 500 à la validation de commande',         'hugo@test.com',    'Je reproduis le bug : le produit supprimé reste dans le panier.', 10),
    ('Erreur 500 à la validation de commande',         'wiam@test.com',    'Priorité haute, le client l''a signalé ce matin.', 8),
    ('Sauvegarde quotidienne de la base',              'youssef@test.com', 'Le script pg_dump est prêt, il reste la planification.', 26),
    ('Sauvegarde quotidienne de la base',              'marwa@test.com',   'Teste aussi la restauration, sinon la sauvegarde ne sert à rien.', 22),
    ('Déploiement Kubernetes sur Minikube',            'wiam@test.com',    'Les pods démarrent, je corrige le CORS sur /api/auth/register.', 12),
    ('Réduire la durée du pipeline',                   'youssef@test.com', 'Avec le cache Maven on gagne environ 2 minutes par run.', 15),
    ('Rédiger le rapport DevOps',                      'marwa@test.com',   'Plan validé : CI, CD, IaC, supervision, Kubernetes, DORA.', 24),
    ('Rédiger le rapport DevOps',                      'wiam@test.com',    'J''écris la partie supervision et Kubernetes ce soir.', 6),
    ('Préparer les slides',                            'wiam@test.com',    'Première version prête, il manque les captures du pipeline.', 5),
    ('Tests E2E Playwright sur staging',               'marwa@test.com',   'Le job e2e-staging bloque la production si un test échoue.', 50),
    ('Scan Trivy des images Docker',                   'wiam@test.com',    'Plus aucune vulnérabilité HIGH depuis le passage à l''image alpine.', 200),
    ('Paiement en ligne sécurisé',                     'omar@test.com',    'J''attends les clés de test du prestataire de paiement.', 40),
    ('Maquette du tableau de bord',                    'ines@test.com',    'Maquette livrée, je passe le relais à Sara.', 600)
) AS v(title, email, content, hours_ago)
JOIN tasks t ON t.title = v.title
JOIN users u ON u.email = v.email;

-- 8. Historique : création, affectation, changements de statut et archivage de chaque tâche
INSERT INTO task_history (task_id, task_title, action, actor, occurred_at, from_value, to_value)
SELECT t.id, t.title, h.action, h.actor, h.occurred_at, h.from_value, h.to_value
FROM seed_tasks s
JOIN tasks t      ON t.title = s.title
JOIN users c      ON c.email = s.creator
LEFT JOIN users a ON a.email = s.assignee
CROSS JOIN LATERAL (VALUES
    ('CREATED',        c.name,                  t.created_at,                                         NULL,          NULL,          TRUE),
    ('ASSIGNED',       c.name,                  t.created_at + interval '1 hour',                     NULL,          a.name,        a.id IS NOT NULL),
    ('STATUS_CHANGED', COALESCE(a.name, c.name), t.created_at + s.age * 0.4 * interval '1 day',       'TODO',        'IN_PROGRESS', s.status IN ('IN_PROGRESS', 'DONE')),
    ('STATUS_CHANGED', COALESCE(a.name, c.name), t.created_at + s.age * 0.8 * interval '1 day',       'IN_PROGRESS', 'DONE',        s.status = 'DONE'),
    ('ARCHIVED',       'Marwa Laamarti',        t.created_at + s.age * 0.9 * interval '1 day',        NULL,          NULL,          s.archived)
) AS h(action, actor, occurred_at, from_value, to_value, keep)
WHERE h.keep;

-- ...quelques modifications, une réaffectation, un archivage annulé
INSERT INTO task_history (task_id, task_title, action, actor, occurred_at, from_value, to_value)
SELECT t.id, t.title, v.action, v.actor, now() - make_interval(hours => v.hours_ago), v.from_value, v.to_value
FROM (VALUES
    ('Panier et calcul du total',             'UPDATED',  'Wiam El Hachami', NULL,              'priority',         48),
    ('Rédiger le rapport DevOps',             'UPDATED',  'Marwa Laamarti',  NULL,              'dueDate,description', 20),
    ('Erreur 500 à la validation de commande', 'UPDATED', 'Wiam El Hachami', NULL,              'priority',         7),
    ('Filtrer les tâches par projet et par catégorie', 'ASSIGNED', 'Marwa Laamarti', 'Omar Tazi', 'Sara Benali',   100),
    ('Rappel par e-mail avant l''échéance',   'ARCHIVED', 'Marwa Laamarti',  NULL,              NULL,               60),
    ('Rappel par e-mail avant l''échéance',   'RESTORED', 'Wiam El Hachami', NULL,              NULL,               50)
) AS v(title, action, actor, from_value, to_value, hours_ago)
JOIN tasks t ON t.title = v.title;

-- Une tâche supprimée : elle n'existe plus, mais son historique reste (piste d'audit)
WITH deleted AS (
    INSERT INTO tasks (title, priority, status, created_by_id)
    SELECT 'Ancienne maquette du logo', 'LOW', 'TODO', id FROM users WHERE email = 'nadia@test.com'
    RETURNING id, title
)
INSERT INTO task_history (task_id, task_title, action, actor, occurred_at)
SELECT id, title, 'CREATED', 'Nadia Cherkaoui', now() - interval '6 days' FROM deleted
UNION ALL
SELECT id, title, 'DELETED', 'Wiam El Hachami', now() - interval '5 days' FROM deleted;
DELETE FROM tasks WHERE title = 'Ancienne maquette du logo';

COMMIT;

-- 9. Résumé
SELECT 'membres' AS donnees, count(*) AS nombre FROM users
UNION ALL SELECT 'projets', count(*) FROM projects
UNION ALL SELECT 'catégories', count(*) FROM categories
UNION ALL SELECT 'tâches', count(*) FROM tasks
UNION ALL SELECT 'tâches archivées', count(*) FROM tasks WHERE archived
UNION ALL SELECT 'commentaires', count(*) FROM task_comments
UNION ALL SELECT 'historique', count(*) FROM task_history;
