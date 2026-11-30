import { Routes } from '@angular/router';
import { authGuard } from './auth/auth.guard';
import { Login } from './login/login';

/**
 * Chargement différé (lazy loading) : chaque page devient un fichier JavaScript séparé,
 * téléchargé seulement quand on l'ouvre. Seule la page de connexion reste dans le bundle initial.
 */
export const routes: Routes = [
  { path: 'login', component: Login },
  {
    path: 'forgot-password',
    loadComponent: () => import('./forgot-password/forgot-password').then((m) => m.ForgotPassword),
  },
  { path: 'register', loadComponent: () => import('./register/register').then((m) => m.Register) },
  {
    path: 'reset-password',
    loadComponent: () => import('./reset-password/reset-password').then((m) => m.ResetPassword),
  },
  {
    path: 'dashboard',
    canActivate: [authGuard],
    loadComponent: () => import('./dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'tasks',
    canActivate: [authGuard],
    loadComponent: () => import('./task-list/task-list').then((m) => m.TaskList),
  },
  {
    path: 'archives',
    canActivate: [authGuard],
    loadComponent: () => import('./archives/archives').then((m) => m.Archives),
  },
  {
    path: 'members',
    canActivate: [authGuard],
    loadComponent: () => import('./members/members').then((m) => m.Members),
  },
  {
    path: 'projects',
    canActivate: [authGuard],
    loadComponent: () => import('./projects/projects').then((m) => m.Projects),
  },
  {
    path: 'categories',
    canActivate: [authGuard],
    loadComponent: () => import('./categories/categories').then((m) => m.Categories),
  },
  {
    path: 'history',
    canActivate: [authGuard],
    loadComponent: () => import('./history/history').then((m) => m.HistoryPage),
  },
  {
    path: 'tasks/new',
    canActivate: [authGuard],
    loadComponent: () => import('./task-form/task-form').then((m) => m.TaskForm),
  },
  {
    path: 'tasks/:id/edit',
    canActivate: [authGuard],
    loadComponent: () => import('./task-form/task-form').then((m) => m.TaskForm),
  },
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  { path: '**', redirectTo: 'dashboard' },
];