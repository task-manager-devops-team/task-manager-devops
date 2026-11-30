import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { HistoryAction, HistoryEvent } from '../models/history';
import { HistoryApi } from '../services/history-api';

const STATUS_LABELS: Record<string, string> = { TODO: 'À faire', IN_PROGRESS: 'En cours', DONE: 'Terminé' };
const FIELD_LABELS: Record<string, string> = {
  title: 'titre',
  description: 'description',
  priority: 'priorité',
  dueDate: 'échéance',
  projectId: 'projet',
  categoryIds: 'catégories',
};

@Component({
  selector: 'app-history',
  imports: [
    DatePipe,
    FormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatTableModule,
  ],
  templateUrl: './history.html',
  styleUrl: './history.css',
})
export class HistoryPage implements OnInit {
  private readonly api = inject(HistoryApi);

  /** Tâche suivie si on arrive depuis « Mes tâches » (?taskId=). */
  readonly taskId = Number(inject(ActivatedRoute).snapshot.queryParamMap.get('taskId')) || null;

  readonly columns = ['at', 'actor', 'action', 'task', 'details'];
  readonly actionLabels: Record<HistoryAction, string> = {
    CREATED: 'Création',
    UPDATED: 'Modification',
    STATUS_CHANGED: 'Statut',
    ASSIGNED: 'Assignation',
    ARCHIVED: 'Archivage',
    RESTORED: 'Restauration',
    DELETED: 'Suppression',
  };
  readonly actionOptions = Object.entries(this.actionLabels) as [HistoryAction, string][];

  readonly events = signal<HistoryEvent[]>([]);
  readonly actionFilter = signal<HistoryAction | ''>('');
  readonly loading = signal(true);
  readonly error = signal(false);
  readonly forbidden = signal(false);

  readonly visibleEvents = computed(() => {
    const action = this.actionFilter();
    return action ? this.events().filter((e) => e.action === action) : this.events();
  });

  readonly taskTitle = computed(() => (this.taskId ? (this.events()[0]?.taskTitle ?? null) : null));

  ngOnInit(): void {
    this.api.getHistory(this.taskId ?? undefined).subscribe({
      next: (events) => {
        this.events.set(events);
        this.loading.set(false);
      },
      error: (e: { status?: number }) => {
        if (e.status === 403) this.forbidden.set(true);
        else this.error.set(true);
        this.loading.set(false);
      },
    });
  }

  actionLabel(action: HistoryAction): string {
    return this.actionLabels[action];
  }

  /** Texte lisible de la colonne « Détail ». */
  describe(event: HistoryEvent): string {
    switch (event.action) {
      case 'STATUS_CHANGED':
        return `${this.status(event.from)} → ${this.status(event.to)}`;
      case 'ASSIGNED':
        return `${event.from ?? 'Non assigné'} → ${event.to ?? 'Non assigné'}`;
      case 'UPDATED': {
        const fields = (event.to ?? '').split(',').filter(Boolean);
        return fields.length ? `Champs : ${fields.map((f) => FIELD_LABELS[f] ?? f).join(', ')}` : '—';
      }
      default:
        return '—';
    }
  }

  private status(code: string | null): string {
    return code ? (STATUS_LABELS[code] ?? code) : '—';
  }
}