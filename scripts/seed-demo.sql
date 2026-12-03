-- =====================================================================
-- Taskflow : données de démonstration (à lancer À LA MAIN, jamais en production)
--
-- ATTENTION : ce script VIDE toutes les tables de l'application (utilisateurs compris)
-- puis les remplit avec des données de test. Les dates sont calculées à partir
-- d'aujourd'hui (CURRENT_DATE) : le script reste valable n'importe quel jour.
--
-- Comptes (mot de passe : Test1234!)
--   marwa@test.com    Marwa Laamarti     CHEF_PROJET
--   wiam@test.com     Wiam               MEMBRE
--   sara@test.com     Sara Benali        MEMBRE
--   youssef@test.com  Youssef El Amrani  MEMBRE
--   ines@test.com     Inès Martin        MEMBRE  désactivée (connexion refusée : 403)
--   karim@test.com    Karim Haddad       MEMBRE  sans mot de passe (« Mot de passe oublié »)
--
-- Lancement (depuis la racine du projet, docker compose démarré) :
--   docker compose cp scripts/seed-demo.sql db:/tmp/seed-demo.sql
--   docker compose exec db psql -U tasks_user -d tasks -v ON_ERROR_STOP=1 -f /tmp/seed-demo.sql
-- =====================================================================

BEGIN;

-- 1. On repart de zéro (l'historique Flyway n'est pas touché)
TRUNCATE TABLE task_comments, task_history, task_categories, tasks,
               categories, projects, password_reset_tokens, users
    RESTART IDENTITY CASCADE;

-- 2. Utilisateurs (hash BCrypt de « Test1234! »)
INSERT INTO users (name, email, password_hash, role, active) VALUES
    ('Marwa Laamarti',    'marwa@test.com',   '$2a$10$Og0Md2Oz0ywFIYqiZ3LCCu9JAiFchhydY59diDDlNIw1hPZ1aMtA6', 'CHEF_PROJET', TRUE),
    ('Wiam',              'wiam@test.com',    '$2a$10$Og0Md2Oz0ywFIYqiZ3LCCu9JAiFchhydY59diDDlNIw1hPZ1aMtA6', 'MEMBRE',      TRUE),
    ('Sara Benali',       'sara@test.com',    '$2a$10$Og0Md2Oz0ywFIYqiZ3LCCu9JAiFchhydY59diDDlNIw1hPZ1aMtA6', 'MEMBRE',      TRUE),
    ('Youssef El Amrani', 'youssef@test.com', '$2a$10$Og0Md2Oz0ywFIYqiZ3LCCu9JAiFchhydY59diDDlNIw1hPZ1aMtA6', 'MEMBRE',      TRUE),
    ('Inès Martin',       'ines@test.com',    '$2a$10$Og0Md2Oz0ywFIYqiZ3LCCu9JAiFchhydY59diDDlNIw1hPZ1aMtA6', 'MEMBRE',      FALSE),
    ('Karim Haddad',      'karim@test.com',   NULL,                                                           'MEMBRE',      TRUE);

-- 3. Projets (US13)
INSERT INTO projects (name, description) VALUES
    ('Taskflow',       'Application web de gestion des tâches en équipe'),
    ('Pipeline CI/CD', 'Build, tests, scan de sécurité et publication des images'),
    ('Soutenance',     'Préparation de la présentation finale');

-- 4. Catégories colorées (US14)
INSERT INTO categories (name, color) VALUES
    ('Bug',           '#d32f2f'),
    ('Documentation', '#1565c0'),
    ('DevOps',        '#7b3fa0'),
    ('Frontend',      '#2e7d32'),
    ('Backend',       '#ef6c00'),
    ('Sécurité',      '#455a64');

-- 5. Tâches. due_in = nombre de jours à partir d'aujourd'hui (NULL = pas d'échéance)
--    Ce que chaque tâche permet de tester est indiqué en commentaire.
INSERT INTO tasks (title, description, priority, due_date, status, archived,
                   assignee_id, created_by_id, project_id, reminder_sent_at)
SELECT v.title, v.description, v.priority, CURRENT_DATE + v.due_in, v.status, v.archived,
       a.id, c.id, p.id, v.reminder_sent_at
FROM (VALUES
    -- US16 : due demain, responsable Marwa -> mail à Marwa
    (1,  'Préparer la démo de soutenance', 'Scénario : connexion, tâches, commentaires, rappels et MailHog', 'HIGH',   1,    'TODO',        FALSE, 'marwa@test.com',   'marwa@test.com',   'Soutenance',     NULL::timestamptz),
    -- US16 : due aujourd'hui, responsable Wiam -> mail à Wiam
    (2,  'Écrire les tests du rappel d''échéance', 'Cas : responsable, créateur, un seul rappel, tâche terminée', 'HIGH', 0, 'IN_PROGRESS', FALSE, 'wiam@test.com',    'marwa@test.com',   'Taskflow',       NULL),
    -- US16 : due demain, SANS responsable -> mail au créateur (Sara)
    (3,  'Rédiger le README de lancement', 'Docker compose, .env, MailHog, comptes de test',                 'MEDIUM', 1,    'TODO',        FALSE, NULL,               'sara@test.com',    'Taskflow',       NULL),
    -- US16 : en retard -> cloche « En retard » pour Youssef, pas de mail
    (4,  'Ajouter le scan Trivy à la CI', 'Bloquer les vulnérabilités HIGH et CRITICAL',                      'HIGH',   -2,   'IN_PROGRESS', FALSE, 'youssef@test.com', 'marwa@test.com',   'Pipeline CI/CD', NULL),
    -- US16 : rappel DÉJÀ envoyé -> pas de deuxième mail
    (5,  'Rejouer le scénario de rollback', 'Redéployer le tag précédent de l''image',                        'HIGH',   1,    'TODO',        FALSE, 'youssef@test.com', 'marwa@test.com',   'Pipeline CI/CD', now() - interval '2 hours'),
    -- US16 : responsable désactivée -> pas de mail
    (6,  'Mettre à jour les dépendances npm', 'npm audit puis mise à jour des paquets',                       'LOW',    1,    'TODO',        FALSE, 'ines@test.com',    'marwa@test.com',   'Taskflow',       NULL),
    -- US16 : terminée -> pas de mail
    (7,  'Vérifier les migrations Flyway', 'Les 9 migrations passent sur une base vide',                      'MEDIUM', 0,    'DONE',        FALSE, 'wiam@test.com',    'wiam@test.com',    'Taskflow',       NULL),
    -- US16 : échéance dans 2 jours -> pas encore de mail
    (8,  'Préparer les slides', 'Architecture, pipeline CI/CD, démo',                                         'MEDIUM', 2,    'TODO',        FALSE, 'marwa@test.com',   'marwa@test.com',   'Soutenance',     NULL),
    -- US15 : tâche avec plusieurs commentaires
    (9,  'Page des commentaires', 'Afficher, publier et supprimer les commentaires d''une tâche',             'MEDIUM', 3,    'IN_PROGRESS', FALSE, 'sara@test.com',    'marwa@test.com',   'Taskflow',       NULL),
    (10, 'Publier les images sur ghcr.io', 'Tag latest et numéro de version',                                 'MEDIUM', 5,    'TODO',        FALSE, 'wiam@test.com',    'marwa@test.com',   'Pipeline CI/CD', NULL),
    (11, 'Corriger l''affichage mobile du menu', 'Le menu latéral cache le contenu sous 600 px',              'MEDIUM', 7,    'TODO',        FALSE, 'karim@test.com',   'marwa@test.com',   'Taskflow',       NULL),
    (12, 'Corriger le 403 CORS derrière Nginx', 'proxy_set_header Host $http_host',                          'HIGH',   -1,   'DONE',        FALSE, 'marwa@test.com',   'marwa@test.com',   'Taskflow',       NULL),
    -- Pas d'échéance, pas de responsable
    (13, 'Script de sauvegarde de la base', 'pg_dump quotidien du volume pgdata',                             'LOW',    NULL, 'TODO',        FALSE, NULL,               'youssef@test.com', 'Pipeline CI/CD', NULL),
    -- US11 : tâches archivées (page Archives)
    (14, 'Configurer le healthcheck Postgres', 'pg_isready dans docker-compose.yml',                          'MEDIUM', -10,  'DONE',        TRUE,  'youssef@test.com', 'marwa@test.com',   'Pipeline CI/CD', NULL),
    (15, 'Maquette du tableau de bord', 'Cartes de statistiques et graphiques',                               'LOW',    -15,  'DONE',        TRUE,  'sara@test.com',    'marwa@test.com',   'Taskflow',       NULL)
) AS v(ord, title, description, priority, due_in, status, archived, assignee, creator, project, reminder_sent_at)
LEFT JOIN users a    ON a.email = v.assignee
LEFT JOIN users c    ON c.email = v.creator
LEFT JOIN projects p ON p.name  = v.project
ORDER BY v.ord;

-- 6. Catégories des tâches
INSERT INTO task_categories (task_id, category_id)
SELECT t.id, c.id
FROM (VALUES
    ('Préparer la démo de soutenance',        'Documentation'),
    ('Écrire les tests du rappel d''échéance', 'Backend'),
    ('Rédiger le README de lancement',        'Documentation'),
    ('Ajouter le scan Trivy à la CI',         'DevOps'),
    ('Ajouter le scan Trivy à la CI',         'Sécurité'),
    ('Rejouer le scénario de rollback',       'DevOps'),
    ('Mettre à jour les dépendances npm',     'Frontend'),
    ('Mettre à jour les dépendances npm',     'Sécurité'),
    ('Vérifier les migrations Flyway',        'Backend'),
    ('Préparer les slides',                   'Documentation'),
    ('Page des commentaires',                 'Frontend'),
    ('Publier les images sur ghcr.io',        'DevOps'),
    ('Corriger l''affichage mobile du menu',  'Bug'),
    ('Corriger l''affichage mobile du menu',  'Frontend'),
    ('Corriger le 403 CORS derrière Nginx',   'Bug'),
    ('Corriger le 403 CORS derrière Nginx',   'DevOps'),
    ('Script de sauvegarde de la base',       'DevOps'),
    ('Configurer le healthcheck Postgres',    'DevOps'),
    ('Maquette du tableau de bord',           'Frontend')
) AS v(title, category)
JOIN tasks t      ON t.title = v.title
JOIN categories c ON c.name  = v.category;

-- 7. Commentaires (US15). hours_ago = il y a combien d'heures
INSERT INTO task_comments (task_id, author_id, author_name, content, created_at)
SELECT t.id, u.id, u.name, v.content, now() - make_interval(hours => v.hours_ago)
FROM (VALUES
    ('Page des commentaires',         'sara@test.com',    'J''ai commencé la liste, il reste la suppression.', 26),
    ('Page des commentaires',         'marwa@test.com',   'Pense au message clair quand on supprime le commentaire d''un autre (403).', 20),
    ('Page des commentaires',         'wiam@test.com',    'L''API est prête : GET, POST et DELETE sur /api/tasks/{id}/comments.', 18),
    ('Ajouter le scan Trivy à la CI', 'youssef@test.com', 'Le scan bloque sur une vulnérabilité HIGH de libxml2.', 50),
    ('Ajouter le scan Trivy à la CI', 'marwa@test.com',   'Passe sur l''image nginx-unprivileged alpine-slim et relance.', 44),
    ('Écrire les tests du rappel d''échéance', 'wiam@test.com', 'Il reste le cas « un seul rappel par tâche ».', 5),
    ('Mettre à jour les dépendances npm', 'ines@test.com', 'Je reprends ça à mon retour.', 72)
) AS v(title, email, content, hours_ago)
JOIN tasks t ON t.title = v.title
JOIN users u ON u.email = v.email;

-- 8. Historique (US12) : création de chaque tâche par son créateur...
INSERT INTO task_history (task_id, task_title, action, actor, occurred_at, from_value, to_value)
SELECT t.id, t.title, 'CREATED', COALESCE(u.name, 'Système'),
       now() - interval '10 days' + make_interval(hours => (t.id * 3)::int), NULL, NULL
FROM tasks t
LEFT JOIN users u ON u.id = t.created_by_id;

-- ...puis quelques changements
INSERT INTO task_history (task_id, task_title, action, actor, occurred_at, from_value, to_value)
SELECT t.id, t.title, v.action, v.actor, now() - make_interval(hours => v.hours_ago), v.from_value, v.to_value
FROM (VALUES
    ('Écrire les tests du rappel d''échéance', 'ASSIGNED',       'Marwa Laamarti',    NULL,          'Wiam',              120),
    ('Écrire les tests du rappel d''échéance', 'STATUS_CHANGED', 'Wiam',              'TODO',        'IN_PROGRESS',       30),
    ('Ajouter le scan Trivy à la CI',          'ASSIGNED',       'Marwa Laamarti',    NULL,          'Youssef El Amrani', 100),
    ('Ajouter le scan Trivy à la CI',          'STATUS_CHANGED', 'Youssef El Amrani', 'TODO',        'IN_PROGRESS',       60),
    ('Corriger le 403 CORS derrière Nginx',    'STATUS_CHANGED', 'Marwa Laamarti',    'IN_PROGRESS', 'DONE',              20),
    ('Préparer la démo de soutenance',         'UPDATED',        'Marwa Laamarti',    NULL,          'dueDate,priority',  10),
    ('Vérifier les migrations Flyway',         'STATUS_CHANGED', 'Wiam',              'IN_PROGRESS', 'DONE',              3),
    ('Configurer le healthcheck Postgres',     'ARCHIVED',       'Marwa Laamarti',    NULL,          NULL,                90),
    ('Maquette du tableau de bord',            'ARCHIVED',       'Marwa Laamarti',    NULL,          NULL,                80),
    ('Page des commentaires',                  'ASSIGNED',       'Marwa Laamarti',    'Wiam',        'Sara Benali',       40)
) AS v(title, action, actor, from_value, to_value, hours_ago)
JOIN tasks t ON t.title = v.title;

-- Une tâche supprimée : elle n'existe plus, mais son historique reste (piste d'audit)
WITH deleted AS (
    INSERT INTO tasks (title, priority, status, created_by_id)
    SELECT 'Ancienne tâche de test', 'LOW', 'TODO', id FROM users WHERE email = 'wiam@test.com'
    RETURNING id, title
)
INSERT INTO task_history (task_id, task_title, action, actor, occurred_at)
SELECT id, title, 'CREATED', 'Wiam', now() - interval '6 days' FROM deleted
UNION ALL
SELECT id, title, 'DELETED', 'Marwa Laamarti', now() - interval '5 days' FROM deleted;
DELETE FROM tasks WHERE title = 'Ancienne tâche de test';

COMMIT;

-- 9. Résumé
SELECT 'utilisateurs' AS donnees, count(*) AS nombre FROM users
UNION ALL SELECT 'projets', count(*) FROM projects
UNION ALL SELECT 'catégories', count(*) FROM categories
UNION ALL SELECT 'tâches', count(*) FROM tasks
UNION ALL SELECT 'commentaires', count(*) FROM task_comments
UNION ALL SELECT 'historique', count(*) FROM task_history;
