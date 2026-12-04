// Faux serveur pour tester le frontend sans le backend.
// Lancement (depuis frontend) : node mock/mock-api.js
// Il respecte le meme contrat que le backend Spring Boot (/api/tasks, /api/users, /api/stats)
// et simule les routes prevues : /api/auth (US0), /api/members (US9), /api/projects (US13),
// /api/categories (US14), /api/history (US12), /api/tasks/:id/comments (US15), /api/reminders (US16).
const http = require('http');
const crypto = require('crypto');

const PORT = process.env.PORT || 8080;
const STATUSES = ['TODO', 'IN_PROGRESS', 'DONE'];
const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH'];

// ---------- Donnees en memoire (remises a zero a chaque lancement) ----------
const users = [
  { id: 1, name: 'Marwa', email: 'marwa@test.com', password: 'Test1234!', role: 'CHEF_PROJET', active: true },
  { id: 2, name: 'Wiam', email: 'wiam@test.com', password: 'Test1234!', role: 'MEMBRE', active: true },
];
let projects = [
  { id: 1, name: 'Taskflow', description: 'Application de gestion des taches' },
  { id: 2, name: 'Pipeline CI/CD', description: 'Build, tests, images et deploiement' },
];
let categories = [
  { id: 1, name: 'Bug', color: '#d32f2f' },
  { id: 2, name: 'Documentation', color: '#1565c0' },
  { id: 3, name: 'DevOps', color: '#7b3fa0' },
];
const day = (offset) => new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10);
let tasks = [
  { id: 1, title: 'Configurer le pipeline CI', description: 'Jobs backend et frontend', priority: 'HIGH', dueDate: day(-3), status: 'DONE', archived: false, assigneeId: 2, projectId: 2, categoryIds: [3] },
  { id: 2, title: 'Ajouter le scan Trivy', description: 'Bloquer HIGH et CRITICAL', priority: 'HIGH', dueDate: day(-1), status: 'IN_PROGRESS', archived: false, assigneeId: 1, projectId: 2, categoryIds: [3, 1] },
  { id: 3, title: 'Tester docker compose up', description: '', priority: 'MEDIUM', dueDate: day(1), status: 'TODO', archived: false, assigneeId: null, projectId: 2, categoryIds: [3], createdById: 2 },
  { id: 4, title: 'Corriger la taille du bundle', description: 'Chargement differe des pages', priority: 'LOW', dueDate: day(7), status: 'TODO', archived: false, assigneeId: 1, projectId: 1, categoryIds: [1] },
  { id: 5, title: 'Script de rollback', description: 'Redeployer le tag precedent', priority: 'MEDIUM', dueDate: day(10), status: 'TODO', archived: false, assigneeId: 2, projectId: 2, categoryIds: [3] },
  { id: 6, title: 'Documenter le lancement local', description: 'README', priority: 'LOW', dueDate: day(-10), status: 'DONE', archived: true, assigneeId: 1, projectId: 1, categoryIds: [2] },
];
// US16 : createur de chaque tache (Marwa par defaut) et date d'envoi du rappel
tasks.forEach((t) => {
  t.createdById = t.createdById ?? 1;
  t.reminderSentAt = null;
});
let nextTaskId = 7;
let nextUserId = 3;
let nextProjectId = 3;
let nextCategoryId = 4;

// US12 : historique des changements (le plus recent a la fin du tableau)
const history = [];
let nextHistoryId = 1;
function record(task, action, actor, from = null, to = null, at = new Date().toISOString()) {
  history.push({ id: nextHistoryId++, taskId: task.id, taskTitle: task.title, action, actor, at, from, to });
}
const ago = (days, hours = 0) => new Date(Date.now() - (days * 24 + hours) * 3600000).toISOString();
tasks.forEach((t) => record(t, 'CREATED', 'Marwa', null, null, ago(12 - t.id)));
record(tasks[0], 'ASSIGNED', 'Marwa', null, 'Wiam', ago(5));
record(tasks[0], 'STATUS_CHANGED', 'Wiam', 'IN_PROGRESS', 'DONE', ago(3));
record(tasks[1], 'STATUS_CHANGED', 'Marwa', 'TODO', 'IN_PROGRESS', ago(1, 4));
record(tasks[5], 'ARCHIVED', 'Marwa', null, null, ago(0, 6));

// US15 : commentaires (du plus ancien au plus recent)
let comments = [
  { id: 1, taskId: 2, authorId: 2, authorName: 'Wiam', content: 'Le scan bloque sur libxml2, je regarde.', createdAt: ago(1, 3) },
  { id: 2, taskId: 2, authorId: 1, authorName: 'Marwa', content: "Essaie l'image alpine-slim.", createdAt: ago(1, 2) },
];
let nextCommentId = 3;
const toComment = (c, user) => {
  const { authorId, ...rest } = c;
  return { ...rest, canDelete: user.role === 'CHEF_PROJET' || authorId === user.id };
};

// US16 : rappel d'echeance. Taches non terminees et non archivees dues aujourd'hui ou demain ;
// le mail (simule dans la console) part au responsable, sinon au createur ; un seul rappel par tache.
const recipientId = (t) => (t.assigneeId != null ? t.assigneeId : t.createdById);
function sendDueReminders() {
  const today = day(0);
  const tomorrow = day(1);
  for (const t of tasks) {
    if (t.archived || t.status === 'DONE' || !t.dueDate || t.reminderSentAt) continue;
    if (t.dueDate < today || t.dueDate > tomorrow) continue;
    const to = users.find((u) => u.id === recipientId(t));
    if (!to || !to.active) continue;
    console.log(`  Rappel (mail simule) pour ${to.email} : "${t.title}" arrive a echeance le ${t.dueDate}`);
    t.reminderSentAt = new Date().toISOString();
  }
}

const revokedTokens = new Set();
const resetTokens = new Map(); // jeton de reinitialisation -> email

// ---------- Outils ----------
const b64 = (obj) => Buffer.from(JSON.stringify(obj)).toString('base64url');
function makeToken(user) {
  const payload = { sub: user.email, name: user.name, role: user.role, exp: Math.floor(Date.now() / 1000) + 3600 };
  return `${b64({ alg: 'none', typ: 'JWT' })}.${b64(payload)}.mock`;
}
function currentUser(req) {
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : null;
  if (!token || revokedTokens.has(token)) return null;
  try {
    const payload = JSON.parse(Buffer.from(token.split('.')[1], 'base64url').toString());
    if (payload.exp * 1000 < Date.now()) return null;
    const user = users.find((u) => u.email === payload.sub);
    return user && user.active ? user : null;
  } catch {
    return null;
  }
}
function toResponse(task) {
  const { createdById, reminderSentAt, ...t } = task; // champs internes, absents de l'API du backend
  const assignee = users.find((u) => u.id === t.assigneeId);
  const project = projects.find((p) => p.id === t.projectId);
  return {
    ...t,
    assigneeId: assignee ? assignee.id : null,
    assigneeName: assignee ? assignee.name : null,
    projectId: project ? project.id : null,
    projectName: project ? project.name : null,
    categoryIds: t.categoryIds.filter((id) => categories.some((c) => c.id === id)),
    categories: categories.filter((c) => t.categoryIds.includes(c.id)),
  };
}
const nameOf = (id) => (id == null ? null : (users.find((u) => u.id === id) || {}).name || null);
const sameValue = (a, b) => JSON.stringify(a ?? null) === JSON.stringify(b ?? null);
// Enregistre dans l'historique les differences entre l'ancienne et la nouvelle version d'une tache
function recordChanges(before, after, actor) {
  if (before.status !== after.status) record(after, 'STATUS_CHANGED', actor, before.status, after.status);
  if (!sameValue(before.assigneeId, after.assigneeId)) {
    record(after, 'ASSIGNED', actor, nameOf(before.assigneeId), nameOf(after.assigneeId));
  }
  if (!before.archived && after.archived) record(after, 'ARCHIVED', actor);
  if (before.archived && !after.archived) record(after, 'RESTORED', actor);
  const edited = ['title', 'description', 'priority', 'dueDate', 'projectId', 'categoryIds'].filter(
    (f) => !sameValue(before[f], after[f]),
  );
  if (edited.length) record(after, 'UPDATED', actor, null, edited.join(','));
}

function send(res, status, body) {
  res.writeHead(status, body === undefined ? {} : { 'Content-Type': 'application/json' });
  res.end(body === undefined ? undefined : JSON.stringify(body));
}
const error = (res, status, message) => send(res, status, { status, message });
function readBody(req) {
  return new Promise((resolve) => {
    let data = '';
    req.on('data', (chunk) => (data += chunk));
    req.on('end', () => {
      try {
        resolve(data ? JSON.parse(data) : {});
      } catch {
        resolve(null);
      }
    });
  });
}
// Verifie un corps de tache ; renvoie un message d'erreur ou null
function invalidTask(body, partial) {
  if (!partial || 'title' in body) {
    if (typeof body.title !== 'string' || body.title.trim() === '') return 'title must not be blank';
    if (body.title.length > 120) return 'title too long';
  }
  if (body.status != null && !STATUSES.includes(body.status)) return 'invalid status';
  if (body.priority != null && !PRIORITIES.includes(body.priority)) return 'invalid priority';
  if (body.assigneeId != null && !users.some((u) => u.id === body.assigneeId)) return 'unknown assignee';
  if (body.projectId != null && !projects.some((p) => p.id === body.projectId)) return 'unknown project';
  if ('categoryIds' in body) {
    if (!Array.isArray(body.categoryIds)) return 'categoryIds must be an array';
    if (body.categoryIds.some((id) => !categories.some((c) => c.id === id))) return 'unknown category';
  }
  return null;
}

// ---------- Routes ----------
async function handle(req, res) {
  const url = new URL(req.url, `http://localhost:${PORT}`);
  const path = url.pathname.replace(/\/$/, '');
  const method = req.method;
  const body = ['POST', 'PUT', 'PATCH'].includes(method) ? await readBody(req) : {};
  if (body === null) return error(res, 400, 'invalid JSON');

  if (method === 'GET' && path === '/api/health') return send(res, 200, { status: 'ok' });

  // --- Authentification (publique) ---
  if (method === 'POST' && path === '/api/auth/register') {
    const { name, email, password } = body;
    if (!name || !email || !password) return error(res, 400, 'name, email and password are required');
    if (users.some((u) => u.email.toLowerCase() === email.toLowerCase())) return error(res, 409, 'email already used');
    users.push({ id: nextUserId++, name, email, password, role: 'MEMBRE', active: true });
    return send(res, 201);
  }
  if (method === 'POST' && path === '/api/auth/login') {
    const user = users.find((u) => u.email.toLowerCase() === String(body.email).toLowerCase() && u.password === body.password);
    if (!user) return error(res, 401, 'bad credentials');
    if (!user.active) return error(res, 403, 'account disabled');
    return send(res, 200, { token: makeToken(user) });
  }
  if (method === 'POST' && path === '/api/auth/forgot-password') {
    const user = users.find((u) => u.email.toLowerCase() === String(body.email).toLowerCase());
    if (user) {
      const token = crypto.randomBytes(16).toString('hex');
      resetTokens.set(token, user.email);
      console.log(`  Lien de reinitialisation : http://localhost:4200/reset-password?token=${token}`);
    }
    return send(res, 204); // meme reponse que l'email existe ou non
  }
  if (method === 'POST' && path === '/api/auth/reset-password') {
    const email = resetTokens.get(body.token);
    if (!email || !body.password) return error(res, 400, 'invalid or expired token');
    users.find((u) => u.email === email).password = body.password;
    resetTokens.delete(body.token);
    return send(res, 204);
  }

  // --- Tout le reste demande un jeton valide ---
  const user = currentUser(req);
  if (!user) return error(res, 401, 'authentication required');

  if (method === 'POST' && path === '/api/auth/logout') {
    revokedTokens.add(req.headers.authorization.slice(7));
    return send(res, 204);
  }
  if (method === 'GET' && path === '/api/users') {
    return send(res, 200, users.filter((u) => u.active).map(({ id, name }) => ({ id, name })));
  }
  // --- US9 : membres (lecture pour tous, modification par la cheffe de projet) ---
  const toMember = ({ id, name, email, role, active }) => ({ id, name, email, role, active });
  if (method === 'GET' && path === '/api/members') return send(res, 200, users.map(toMember));
  if (method === 'POST' && path === '/api/members') {
    if (user.role !== 'CHEF_PROJET') return error(res, 403, 'only CHEF_PROJET can manage members');
    const { name, email, role = 'MEMBRE' } = body;
    if (!name || !email) return error(res, 400, 'name and email are required');
    if (!['CHEF_PROJET', 'MEMBRE'].includes(role)) return error(res, 400, 'invalid role');
    if (users.some((u) => u.email.toLowerCase() === email.toLowerCase())) return error(res, 409, 'email already used');
    const member = { id: nextUserId++, name, email, password: null, role, active: true };
    users.push(member);
    return send(res, 201, toMember(member));
  }
  const memberMatch = path.match(/^\/api\/members\/(\d+)$/);
  if (memberMatch && ['PUT', 'PATCH', 'DELETE'].includes(method)) {
    if (user.role !== 'CHEF_PROJET') return error(res, 403, 'only CHEF_PROJET can manage members');
    const member = users.find((u) => u.id === Number(memberMatch[1]));
    if (!member) return error(res, 404, 'member not found');
    const isSelf = member.id === user.id;

    if (method === 'PUT') {
      const { name, email, role } = body;
      if (!name || !email) return error(res, 400, 'name and email are required');
      if (!['CHEF_PROJET', 'MEMBRE'].includes(role)) return error(res, 400, 'invalid role');
      if (isSelf && role !== member.role) return error(res, 400, 'you cannot change your own role');
      const taken = users.some((u) => u.id !== member.id && u.email.toLowerCase() === email.toLowerCase());
      if (taken) return error(res, 409, 'email already used');
      Object.assign(member, { name, email, role });
      return send(res, 200, toMember(member));
    }
    if (method === 'PATCH') {
      if (typeof body.active !== 'boolean') return error(res, 400, 'active must be true or false');
      if (isSelf) return error(res, 400, 'you cannot deactivate yourself');
      member.active = body.active;
      return send(res, 200, toMember(member));
    }
    // DELETE
    if (isSelf) return error(res, 400, 'you cannot remove yourself');
    users.splice(users.indexOf(member), 1);
    tasks.forEach((t) => {
      if (t.assigneeId === member.id) t.assigneeId = null;
      if (t.createdById === member.id) t.createdById = null;
    });
    comments.forEach((c) => {
      if (c.authorId === member.id) c.authorId = null; // le nom reste affiche
    });
    return send(res, 204);
  }
  // --- US13 : projets (tout utilisateur connecte) ---
  const toProject = (p) => ({ ...p, taskCount: tasks.filter((t) => t.projectId === p.id && !t.archived).length });
  const nameTaken = (name, exceptId) =>
    projects.some((p) => p.id !== exceptId && p.name.toLowerCase() === name.trim().toLowerCase());
  if (method === 'GET' && path === '/api/projects') return send(res, 200, projects.map(toProject));
  if (method === 'POST' && path === '/api/projects') {
    if (typeof body.name !== 'string' || !body.name.trim()) return error(res, 400, 'name must not be blank');
    if (nameTaken(body.name)) return error(res, 409, 'project name already used');
    const project = { id: nextProjectId++, name: body.name.trim(), description: body.description || null };
    projects.push(project);
    return send(res, 201, toProject(project));
  }
  const projectMatch = path.match(/^\/api\/projects\/(\d+)$/);
  if (projectMatch && ['PUT', 'DELETE'].includes(method)) {
    const project = projects.find((p) => p.id === Number(projectMatch[1]));
    if (!project) return error(res, 404, 'project not found');
    if (method === 'PUT') {
      if (typeof body.name !== 'string' || !body.name.trim()) return error(res, 400, 'name must not be blank');
      if (nameTaken(body.name, project.id)) return error(res, 409, 'project name already used');
      Object.assign(project, { name: body.name.trim(), description: body.description || null });
      return send(res, 200, toProject(project));
    }
    // DELETE : les taches du projet restent, sans projet
    projects = projects.filter((p) => p !== project);
    tasks.forEach((t) => {
      if (t.projectId === project.id) t.projectId = null;
    });
    return send(res, 204);
  }
  // --- US14 : categories colorees (tout utilisateur connecte) ---
  const toCategory = (c) => ({ ...c, taskCount: tasks.filter((t) => t.categoryIds.includes(c.id) && !t.archived).length });
  const invalidCategory = (b, exceptId) => {
    if (typeof b.name !== 'string' || !b.name.trim()) return [400, 'name must not be blank'];
    if (typeof b.color !== 'string' || !/^#[0-9a-fA-F]{6}$/.test(b.color)) return [400, 'color must be #RRGGBB'];
    const taken = categories.some((c) => c.id !== exceptId && c.name.toLowerCase() === b.name.trim().toLowerCase());
    return taken ? [409, 'category name already used'] : null;
  };
  if (method === 'GET' && path === '/api/categories') return send(res, 200, categories.map(toCategory));
  if (method === 'POST' && path === '/api/categories') {
    const problem = invalidCategory(body);
    if (problem) return error(res, ...problem);
    const category = { id: nextCategoryId++, name: body.name.trim(), color: body.color };
    categories.push(category);
    return send(res, 201, toCategory(category));
  }
  const categoryMatch = path.match(/^\/api\/categories\/(\d+)$/);
  if (categoryMatch && ['PUT', 'DELETE'].includes(method)) {
    const category = categories.find((c) => c.id === Number(categoryMatch[1]));
    if (!category) return error(res, 404, 'category not found');
    if (method === 'PUT') {
      const problem = invalidCategory(body, category.id);
      if (problem) return error(res, ...problem);
      Object.assign(category, { name: body.name.trim(), color: body.color });
      return send(res, 200, toCategory(category));
    }
    // DELETE : la categorie est retiree des taches, qui restent
    categories = categories.filter((c) => c !== category);
    tasks.forEach((t) => {
      t.categoryIds = t.categoryIds.filter((id) => id !== category.id);
    });
    return send(res, 204);
  }
  // --- US12 : historique (reserve a la cheffe de projet) ---
  if (method === 'GET' && path === '/api/history') {
    if (user.role !== 'CHEF_PROJET') return error(res, 403, 'only CHEF_PROJET can read history');
    const taskId = Number(url.searchParams.get('taskId')) || null;
    const list = history.filter((h) => !taskId || h.taskId === taskId);
    return send(res, 200, [...list].reverse());
  }
  // --- US16 : mes rappels (meme destinataire que le mail : responsable, sinon createur) ---
  if (method === 'GET' && path === '/api/reminders') {
    const today = day(0);
    const mine = tasks
      .filter((t) => !t.archived && t.status !== 'DONE' && t.dueDate && t.dueDate <= day(1))
      .filter((t) => recipientId(t) === user.id)
      .sort((a, b) => a.dueDate.localeCompare(b.dueDate))
      .map((t) => ({
        taskId: t.id,
        title: t.title,
        dueDate: t.dueDate,
        status: t.status,
        overdue: t.dueDate < today,
        reminderSent: !!t.reminderSentAt,
      }));
    return send(res, 200, mine);
  }
  // --- US15 : commentaires d'une tache ---
  const commentsMatch = path.match(/^\/api\/tasks\/(\d+)\/comments(?:\/(\d+))?$/);
  if (commentsMatch) {
    const task = tasks.find((t) => t.id === Number(commentsMatch[1]));
    if (!task) return error(res, 404, 'task not found');
    const commentId = commentsMatch[2] ? Number(commentsMatch[2]) : null;
    if (!commentId && method === 'GET') {
      return send(res, 200, comments.filter((c) => c.taskId === task.id).map((c) => toComment(c, user)));
    }
    if (!commentId && method === 'POST') {
      const content = typeof body.content === 'string' ? body.content.trim() : '';
      if (!content) return error(res, 400, 'content must not be blank');
      if (content.length > 1000) return error(res, 400, 'content too long');
      const comment = { id: nextCommentId++, taskId: task.id, authorId: user.id, authorName: user.name, content, createdAt: new Date().toISOString() };
      comments.push(comment);
      return send(res, 201, toComment(comment, user));
    }
    if (commentId && method === 'DELETE') {
      const comment = comments.find((c) => c.id === commentId && c.taskId === task.id);
      if (!comment) return error(res, 404, 'comment not found');
      if (user.role !== 'CHEF_PROJET' && comment.authorId !== user.id) {
        return error(res, 403, 'you can only delete your own comments');
      }
      comments = comments.filter((c) => c !== comment);
      return send(res, 204);
    }
  }
  // Tableau de bord : equipe pour le chef de projet, ses taches pour un membre (meme contrat que le backend)
  if (method === 'GET' && path === '/api/stats') {
    const team = user.role === 'CHEF_PROJET';
    const mine = (t) => team || t.assigneeId === user.id;
    const active = tasks.filter((t) => !t.archived && mine(t));
    const today = day(0);
    const tomorrow = day(1);
    const count = (key, values) => Object.fromEntries(values.map((v) => [v, active.filter((t) => t[key] === v).length]));
    const group = (id, name, list) => ({
      id,
      name,
      total: list.length,
      todo: list.filter((t) => t.status === 'TODO').length,
      inProgress: list.filter((t) => t.status === 'IN_PROGRESS').length,
      done: list.filter((t) => t.status === 'DONE').length,
    });
    const byAssignee = [];
    if (team) {
      users
        .filter((u) => u.active)
        .sort((a, b) => a.name.localeCompare(b.name))
        .forEach((u) => byAssignee.push(group(u.id, u.name, active.filter((t) => t.assigneeId === u.id))));
      const unassigned = active.filter((t) => t.assigneeId == null);
      if (unassigned.length) byAssignee.push(group(null, 'Non assigné', unassigned));
    }
    const byProject = projects
      .map((p) => group(p.id, p.name, active.filter((t) => t.projectId === p.id)))
      .filter((g) => g.total > 0)
      .sort((a, b) => b.total - a.total);
    const withoutProject = active.filter((t) => t.projectId == null);
    if (withoutProject.length) byProject.push(group(null, 'Sans projet', withoutProject));
    const days = Math.min(90, Math.max(7, Number(url.searchParams.get('days')) || 14));
    const ids = new Set(tasks.filter(mine).map((t) => t.id));
    const trend = Array.from({ length: days }, (_, i) => {
      const date = day(i - days + 1);
      const events = history.filter((h) => h.at.slice(0, 10) === date && (team || ids.has(h.taskId)));
      return {
        date,
        created: events.filter((h) => h.action === 'CREATED').length,
        completed: events.filter((h) => h.action === 'STATUS_CHANGED' && h.to === 'DONE').length,
      };
    });
    return send(res, 200, {
      scope: team ? 'TEAM' : 'MINE',
      total: active.length,
      overdue: active.filter((t) => t.status !== 'DONE' && t.dueDate && t.dueDate < today).length,
      dueSoon: active.filter((t) => t.status !== 'DONE' && t.dueDate && t.dueDate >= today && t.dueDate <= tomorrow).length,
      byStatus: count('status', STATUSES),
      byPriority: count('priority', PRIORITIES),
      byAssignee,
      byProject,
      trend,
    });
  }

  // Le chef de projet voit toutes les taches ; un membre seulement celles qui lui sont assignees
  if (method === 'GET' && path === '/api/tasks') {
    const visible = user.role === 'CHEF_PROJET' ? tasks : tasks.filter((t) => t.assigneeId === user.id);
    return send(res, 200, visible.map(toResponse));
  }
  if (method === 'POST' && path === '/api/tasks') {
    if (body.assigneeId != null && user.role !== 'CHEF_PROJET') return error(res, 403, 'only CHEF_PROJET can assign');
    const message = invalidTask(body, false);
    if (message) return error(res, 400, message);
    const task = {
      id: nextTaskId++,
      title: body.title.trim(),
      description: body.description || '',
      priority: body.priority || 'MEDIUM',
      dueDate: body.dueDate || null,
      status: body.status || 'TODO',
      archived: false,
      // un membre cree ses propres taches : elles lui sont assignees
      assigneeId: user.role === 'CHEF_PROJET' ? (body.assigneeId ?? null) : user.id,
      projectId: body.projectId ?? null,
      categoryIds: [...new Set(body.categoryIds ?? [])],
      createdById: user.id,
      reminderSentAt: null,
    };
    tasks.push(task);
    record(task, 'CREATED', user.name);
    return send(res, 201, toResponse(task));
  }

  const match = path.match(/^\/api\/tasks\/(\d+)$/);
  if (match) {
    const task = tasks.find((t) => t.id === Number(match[1]));
    if (!task) return error(res, 404, 'task not found');
    if (method === 'GET') return send(res, 200, toResponse(task));
    if (method === 'DELETE') {
      // US17 : un membre ne supprime que ses taches (creees par lui ou qui lui sont assignees)
      const own = task.createdById === user.id || task.assigneeId === user.id;
      if (user.role !== 'CHEF_PROJET' && !own) return error(res, 403, 'you can only delete your own tasks');
      tasks = tasks.filter((t) => t !== task);
      comments = comments.filter((c) => c.taskId !== task.id);
      record(task, 'DELETED', user.name);
      return send(res, 204);
    }
    if (method === 'PUT' || method === 'PATCH') {
      const partial = method === 'PATCH';
      const message = invalidTask(body, partial);
      if (message) return error(res, 400, message);
      // US8 : seule la cheffe de projet peut changer le responsable
      if ('assigneeId' in body && body.assigneeId !== task.assigneeId && user.role !== 'CHEF_PROJET') {
        return error(res, 403, 'only CHEF_PROJET can assign');
      }
      const before = { ...task, categoryIds: [...task.categoryIds] };
      const fields = ['title', 'description', 'priority', 'dueDate', 'status', 'archived', 'assigneeId', 'projectId'];
      for (const field of fields) {
        if (field in body) task[field] = field === 'title' ? body.title.trim() : body[field];
      }
      if ('categoryIds' in body) task.categoryIds = [...new Set(body.categoryIds)];
      recordChanges(before, task, user.name);
      return send(res, 200, toResponse(task));
    }
  }
  return error(res, 404, `no route for ${method} ${path}`);
}

http
  .createServer((req, res) => {
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, PATCH, DELETE, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
    if (req.method === 'OPTIONS') return send(res, 204);
    console.log(`${req.method} ${req.url}`);
    handle(req, res).catch((e) => {
      console.error(e);
      error(res, 500, 'mock error');
    });
  })
  .listen(PORT, () => {
    sendDueReminders();
    setInterval(sendDueReminders, 60 * 1000); // le backend le fait toutes les heures (chaque minute avec docker compose)
    console.log(`Faux serveur pret sur http://localhost:${PORT}/api`);
    console.log('Comptes : marwa@test.com (CHEF_PROJET) et wiam@test.com (MEMBRE), mot de passe Test1234!');
  });