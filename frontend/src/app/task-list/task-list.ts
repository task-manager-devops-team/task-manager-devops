import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { FormsModule } from '@angular/forms';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule, Sort } from '@angular/material/sort';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CategoryRef } from '../models/category';
import { Task, TaskPriority, TaskStatus } from '../models/task';
import { AuthApi } from '../services/auth-api';
import { TaskApi } from '../services/task-api';
import { AssignDialog } from './assign-dialog';
import { CommentsDialog } from './comments-dialog';
import { DeleteDialog } from './delete-dialog';

@Component({
  selector: 'app-task-list',
  imports: [
    DatePipe,
    FormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatSortModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatDialogModule,
    MatIconModule,
    MatMenuModule,
    MatProgressSpinnerModule,
    MatTableModule,
    MatTooltipModule,
  ],
  templateUrl: './task-list.html',
  styleUrl: './task-list.css',
})
export class TaskList implements OnInit {
  private readonly api = inject(TaskApi);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthApi);
  private readonly route = inject(ActivatedRoute);

  readonly isManager = this.auth.isProjectManager;
  readonly forbidden = signal(false);
  /** US17 : message affiché quand un membre tente de supprimer la tâche d'un autre (403). */
  readonly deleteForbidden = signal(false);

  readonly displayedColumns = ['title', 'project', 'assignee', 'priority', 'dueDate', 'status', 'actions'];

  readonly statusLabels: Record<TaskStatus, string> = {
    TODO: 'À faire',
    IN_PROGRESS: 'En cours',
    DONE: 'Terminé',
  };

  readonly priorityLabels: Record<TaskPriority, string> = {
    LOW: 'Basse',
    MEDIUM: 'Moyenne',
    HIGH: 'Haute',
  };

  readonly tasks = signal<Task[]>([]);

  /** Le chef de projet voit toutes les tâches ; un membre seulement les siennes (filtré par le backend). */
  readonly title = computed(() => (this.isManager() ? 'Toutes les tâches' : 'Mes tâches'));

  // Les filtres peuvent être préremplis par l'URL (liens du tableau de bord, des pages Projets et Catégories).
  readonly search = signal('');
  readonly statusFilter = signal<TaskStatus | ''>(this.choice('status', ['TODO', 'IN_PROGRESS', 'DONE']));
  readonly priorityFilter = signal<TaskPriority | ''>(this.choice('priority', ['LOW', 'MEDIUM', 'HIGH']));
  /** 'none' = tâches sans responsable. */
  readonly assigneeFilter = signal<number | '' | 'none'>(this.idParam('assigneeId'));
  /** US13 : filtre projet, prérempli par ?projectId= ('none' = sans projet). */
  readonly projectFilter = signal<number | '' | 'none'>(this.idParam('projectId'));
  /** US14 : filtre catégorie, prérempli par ?categoryId= depuis la page Catégories. */
  readonly categoryFilter = signal<number | ''>(Number(this.route.snapshot.queryParamMap.get('categoryId')) || '');
  /** Échéance : 'late' = en retard, 'soon' = aujourd'hui ou demain (cartes du tableau de bord). */
  readonly dueFilter = signal<'' | 'late' | 'soon'>(this.choice('due', ['late', 'soon']));
  readonly sort = signal<Sort>({ active: '', direction: '' });

  readonly assignees = computed(() => {
    const seen = new Map<number, string>();
    for (const t of this.tasks()) {
      if (t.assigneeId != null && t.assigneeName) seen.set(t.assigneeId, t.assigneeName);
    }
    return [...seen].map(([id, name]) => ({ id, name }));
  });

  readonly projects = computed(() => {
    const seen = new Map<number, string>();
    for (const t of this.tasks()) {
      if (t.projectId != null && t.projectName) seen.set(t.projectId, t.projectName);
    }
    return [...seen].map(([id, name]) => ({ id, name }));
  });

  readonly categories = computed(() => {
    const seen = new Map<number, CategoryRef>();
    for (const t of this.tasks()) {
      for (const c of t.categories ?? []) seen.set(c.id, c);
    }
    return [...seen.values()];
  });

  readonly visibleTasks = computed(() => {
    const q = this.search().trim().toLowerCase();
    const status = this.statusFilter();
    const priority = this.priorityFilter();
    const assignee = this.assigneeFilter();
    const project = this.projectFilter();
    const category = this.categoryFilter();
    const due = this.dueFilter();
    const rank: Record<TaskPriority, number> = { LOW: 0, MEDIUM: 1, HIGH: 2 };

    let list = this.tasks().filter(
      (t) =>
        !t.archived &&
        (!q || t.title.toLowerCase().includes(q)) &&
        (!status || t.status === status) &&
        (!priority || t.priority === priority) &&
        (assignee === '' || (assignee === 'none' ? t.assigneeId == null : t.assigneeId === assignee)) &&
        (project === '' || (project === 'none' ? t.projectId == null : t.projectId === project)) &&
        (category === '' || (t.categoryIds ?? []).includes(category)) &&
        (!due || (due === 'late' ? this.dueState(t) === 'late' : ['today', 'soon'].includes(this.dueState(t)))),
    );

    const { active, direction } = this.sort();
    if (active && direction) {
      const sign = direction === 'asc' ? 1 : -1;
      list = [...list].sort((a, b) => {
        switch (active) {
          case 'title':
            return sign * a.title.localeCompare(b.title, 'fr');
          case 'assignee':
            return sign * (a.assigneeName ?? '').localeCompare(b.assigneeName ?? '', 'fr');
          case 'priority':
            return sign * (rank[a.priority] - rank[b.priority]);
          case 'dueDate':
            return sign * (a.dueDate ?? '9999').localeCompare(b.dueDate ?? '9999');
          case 'status':
            return sign * a.status.localeCompare(b.status);
          default:
            return 0;
        }
      });
    }
    return list;
  });

  readonly hasFilters = computed(
    () =>
      !!(
        this.search() ||
        this.statusFilter() ||
        this.priorityFilter() ||
        this.assigneeFilter() !== '' ||
        this.projectFilter() !== '' ||
        this.categoryFilter() !== '' ||
        this.dueFilter()
      ),
  );

  resetFilters(): void {
    this.search.set('');
    this.statusFilter.set('');
    this.priorityFilter.set('');
    this.assigneeFilter.set('');
    this.projectFilter.set('');
    this.categoryFilter.set('');
    this.dueFilter.set('');
  }

  /** Valeur d'un paramètre d'URL si elle fait partie des valeurs permises, sinon '' (aucun filtre). */
  private choice<T extends string>(name: string, allowed: T[]): T | '' {
    const value = this.route.snapshot.queryParamMap.get(name);
    return allowed.includes(value as T) ? (value as T) : '';
  }

  /** Identifiant numérique d'un paramètre d'URL, ou 'none' (sans responsable / sans projet). */
  private idParam(name: string): number | '' | 'none' {
    const value = this.route.snapshot.queryParamMap.get(name);
    if (value === 'none') return 'none';
    return Number(value) || '';
  }
  readonly loading = signal(true);
  readonly error = signal(false);
  readonly actionError = signal(false);

  /** Initiales affichées dans la pastille du responsable (« Marwa Laamarti » -> « ML »). */
  initials(name: string): string {
    return name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((part) => part[0].toUpperCase())
      .join('');
  }

  /** Couleur stable de la pastille, calculée à partir du nom. */
  avatarColor(name: string): string {
    const colors = ['#7b3fa0', '#c2185b', '#1565c0', '#2e7d32', '#ef6c00', '#455a64'];
    const sum = [...name].reduce((total, char) => total + char.charCodeAt(0), 0);
    return colors[sum % colors.length];
  }

  /** État de l'échéance d'une tâche non terminée : en retard, aujourd'hui, demain. */
  dueState(task: Task): 'late' | 'today' | 'soon' | 'normal' {
    if (!task.dueDate || task.status === 'DONE') return 'normal';
    const day = (offset: number) => {
      const d = new Date();
      d.setDate(d.getDate() + offset);
      return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    };
    if (task.dueDate < day(0)) return 'late';
    if (task.dueDate === day(0)) return 'today';
    if (task.dueDate === day(1)) return 'soon';
    return 'normal';
  }

  readonly dueLabels: Record<string, string> = { late: 'En retard', today: "Aujourd'hui", soon: 'Demain' };

  priorityLabel(priority: TaskPriority): string {
    return this.priorityLabels[priority];
  }

  statusLabel(status: TaskStatus): string {
    return this.statusLabels[status];
  }

  ngOnInit(): void {
    this.api.getTasks().subscribe({
      next: (tasks) => {
        this.tasks.set(tasks);
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });
  }

  readonly statusOptions: { value: TaskStatus; label: string }[] = [
    { value: 'TODO', label: 'À faire' },
    { value: 'IN_PROGRESS', label: 'En cours' },
    { value: 'DONE', label: 'Terminé' },
  ];

  changeStatus(task: Task, status: TaskStatus): void {
    if (status === task.status) return;
    const previous = task.status;
    this.actionError.set(false);
    this.setStatus(task.id, status);
    this.api.updateStatus(task.id, status).subscribe({
      error: () => {
        this.setStatus(task.id, previous);
        this.actionError.set(true);
      },
    });
  }

  private setStatus(id: number, status: TaskStatus): void {
    this.tasks.update((list) => list.map((t) => (t.id === id ? { ...t, status } : t)));
  }

  assign(task: Task): void {
    this.dialog
      .open(AssignDialog, { data: task, width: '380px' })
      .afterClosed()
      .subscribe((result) => {
        if (!result) return;
        this.forbidden.set(false);
        this.actionError.set(false);
        this.api.assign(task.id, result.assigneeId).subscribe({
          next: (updated) =>
            this.tasks.update((list) =>
              list.map((t) =>
                t.id === task.id
                  ? { ...t, assigneeId: updated.assigneeId, assigneeName: updated.assigneeName }
                  : t,
              ),
            ),
          error: (e: { status?: number }) => {
            if (e.status === 403) {
              this.forbidden.set(true);
            } else {
              this.actionError.set(true);
            }
          },
        });
      });
  }

  /** US15 : ouvre les commentaires de la tâche. */
  openComments(task: Task): void {
    this.dialog.open(CommentsDialog, { data: task, width: '560px', maxWidth: '95vw' });
  }

  archive(task: Task): void {
    this.actionError.set(false);
    this.api.archive(task.id, true).subscribe({
      next: () =>
        this.tasks.update((list) => list.map((t) => (t.id === task.id ? { ...t, archived: true } : t))),
      error: () => this.actionError.set(true),
    });
  }

  remove(task: Task): void {
    this.dialog
      .open(DeleteDialog)
      .afterClosed()
      .subscribe((confirmed) => {
        if (!confirmed) return;
        this.actionError.set(false);
        this.deleteForbidden.set(false);
        this.api.deleteTask(task.id).subscribe({
          next: () => this.tasks.update((list) => list.filter((t) => t.id !== task.id)),
          error: (e: { status?: number }) => {
            if (e.status === 403) {
              this.deleteForbidden.set(true);
            } else {
              this.actionError.set(true);
            }
          },
        });
      });
  }
}