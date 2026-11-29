import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { Project, ProjectCreate } from '../models/project';
import { ProjectApi } from '../services/project-api';
import { DeleteProjectDialog } from './delete-project-dialog';
import { ProjectDialog } from './project-dialog';

@Component({
  selector: 'app-projects',
  imports: [RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule, MatTableModule],
  templateUrl: './projects.html',
  styleUrl: './projects.css',
})
export class Projects implements OnInit {
  private readonly api = inject(ProjectApi);
  private readonly dialog = inject(MatDialog);

  readonly columns = ['name', 'description', 'taskCount', 'actions'];
  readonly projects = signal<Project[]>([]);
  readonly loading = signal(true);
  readonly error = signal(false);
  /** Message affiché après une action en échec. */
  readonly actionError = signal<string | null>(null);

  ngOnInit(): void {
    this.api.getProjects().subscribe({
      next: (projects) => {
        this.projects.set(projects);
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });
  }

  openCreate(): void {
    this.dialog
      .open(ProjectDialog, { width: '420px' })
      .afterClosed()
      .subscribe((data: ProjectCreate | null | undefined) => {
        if (data) this.create(data);
      });
  }

  create(data: ProjectCreate): void {
    this.actionError.set(null);
    this.api.createProject(data).subscribe({
      next: (created) => this.projects.update((list) => [...list, created]),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'La création')),
    });
  }

  openEdit(project: Project): void {
    this.dialog
      .open(ProjectDialog, { data: project, width: '420px' })
      .afterClosed()
      .subscribe((data: ProjectCreate | null | undefined) => {
        if (data) this.update(project, data);
      });
  }

  update(project: Project, data: ProjectCreate): void {
    this.actionError.set(null);
    this.api.updateProject(project.id, data).subscribe({
      next: (updated) => this.projects.update((list) => list.map((p) => (p.id === updated.id ? updated : p))),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'La modification')),
    });
  }

  confirmDelete(project: Project): void {
    this.dialog
      .open(DeleteProjectDialog, { data: project, width: '400px' })
      .afterClosed()
      .subscribe((confirmed: boolean | undefined) => {
        if (confirmed) this.remove(project);
      });
  }

  remove(project: Project): void {
    this.actionError.set(null);
    this.api.deleteProject(project.id).subscribe({
      next: () => this.projects.update((list) => list.filter((p) => p.id !== project.id)),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'La suppression')),
    });
  }

  private messageFor(status: number | undefined, action: string): string {
    if (status === 409) return 'Un projet porte déjà ce nom.';
    return `${action} a échoué. Réessayez.`;
  }
}