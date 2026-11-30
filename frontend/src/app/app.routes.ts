import { Routes } from '@angular/router';
import { authGuard } from './auth/auth.guard';
import { Archives } from './archives/archives';
import { Dashboard } from './dashboard/dashboard';
import { ForgotPassword } from './forgot-password/forgot-password';
import { Login } from './login/login';
import { Members } from './members/members';
import { Projects } from './projects/projects';
import { Categories } from './categories/categories';
import { HistoryPage } from './history/history';
import { Register } from './register/register';
import { ResetPassword } from './reset-password/reset-password';
import { TaskForm } from './task-form/task-form';
import { TaskList } from './task-list/task-list';

export const routes: Routes = [
  { path: 'login', component: Login },
  { path: 'forgot-password', component: ForgotPassword },
  { path: 'register', component: Register },
  { path: 'reset-password', component: ResetPassword },
  { path: 'dashboard', component: Dashboard, canActivate: [authGuard] },
  { path: 'tasks', component: TaskList, canActivate: [authGuard] },
  { path: 'archives', component: Archives, canActivate: [authGuard] },
  { path: 'members', component: Members, canActivate: [authGuard] },
  { path: 'projects', component: Projects, canActivate: [authGuard] },
  { path: 'categories', component: Categories, canActivate: [authGuard] },
  { path: 'history', component: HistoryPage, canActivate: [authGuard] },
  { path: 'tasks/new', component: TaskForm, canActivate: [authGuard] },
  { path: 'tasks/:id/edit', component: TaskForm, canActivate: [authGuard] },
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  { path: '**', redirectTo: 'dashboard' },
];