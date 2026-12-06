import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { DayCount, GroupCount, Stats } from '../models/stats';
import { TaskPriority, TaskStatus } from '../models/task';
import { TaskApi } from '../services/task-api';

/** Couleurs des statuts (palette validée : contraste et daltonisme). */
export const STATUS_COLORS: Record<TaskStatus, string> = {
  TODO: '#7e6bc4',
  IN_PROGRESS: '#c77800',
  DONE: '#00927f',
};

interface Tip {
  x: number;
  y: number;
  /** Près du bord droit, l'info-bulle passe à gauche du pointeur. */
  flip: boolean;
  title: string;
  lines: { label: string; value: string; color?: string }[];
}

interface DonutSegment {
  key: TaskStatus;
  label: string;
  count: number;
  color: string;
  dash: string;
  offset: number;
}

// Dimensions du graphique d'activité (unités du viewBox SVG)
const CHART_W = 640;
const CHART_H = 220;
const PAD = { left: 34, right: 14, top: 14, bottom: 30 };
const DONUT_R = 70;
const DONUT_C = 2 * Math.PI * DONUT_R;

@Component({
  selector: 'app-dashboard',
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, MatTooltipModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
})
export class Dashboard implements OnInit {
  private readonly api = inject(TaskApi);
  private readonly router = inject(Router);

  readonly colors = STATUS_COLORS;
  readonly chart = { w: CHART_W, h: CHART_H, pad: PAD };
  readonly periods = [7, 14, 30];

  readonly statusRows: { key: TaskStatus; label: string }[] = [
    { key: 'TODO', label: 'À faire' },
    { key: 'IN_PROGRESS', label: 'En cours' },
    { key: 'DONE', label: 'Terminé' },
  ];

  readonly priorityRows: { key: TaskPriority; label: string }[] = [
    { key: 'HIGH', label: 'Haute' },
    { key: 'MEDIUM', label: 'Moyenne' },
    { key: 'LOW', label: 'Basse' },
  ];

  readonly stats = signal<Stats | null>(null);
  readonly loading = signal(true);
  readonly error = signal(false);
  readonly days = signal(14);
  readonly updatedAt = signal<Date | null>(null);
  readonly showTable = signal(false);

  /** Interactions : segment survolé du donut, jour survolé du graphique, info-bulle. */
  readonly hoveredStatus = signal<TaskStatus | null>(null);
  readonly hoverIndex = signal<number | null>(null);
  readonly tip = signal<Tip | null>(null);

  readonly isTeam = computed(() => this.stats()?.scope === 'TEAM');

  readonly rate = computed(() => {
    const s = this.stats();
    return s && s.total > 0 ? Math.round((s.byStatus.DONE / s.total) * 100) : 0;
  });

  // ---------- Donut des statuts ----------
  readonly donut = computed<DonutSegment[]>(() => {
    const s = this.stats();
    if (!s || s.total === 0) return [];
    const gap = 3; // espace blanc entre deux parts
    let offset = 0;
    return this.statusRows
      .filter((row) => s.byStatus[row.key] > 0)
      .map((row) => {
        const length = (s.byStatus[row.key] / s.total) * DONUT_C;
        const visible = Math.max(length - gap, 1);
        const segment: DonutSegment = {
          key: row.key,
          label: row.label,
          count: s.byStatus[row.key],
          color: STATUS_COLORS[row.key],
          dash: `${visible} ${DONUT_C - visible}`,
          offset: -offset,
        };
        offset += length;
        return segment;
      });
  });

  readonly donutCenter = computed(() => {
    const s = this.stats();
    const hovered = this.hoveredStatus();
    if (!s) return { value: '0', label: 'tâches' };
    if (hovered) {
      const row = this.statusRows.find((r) => r.key === hovered)!;
      return { value: String(s.byStatus[hovered]), label: row.label.toLowerCase() };
    }
    return { value: String(s.total), label: s.total > 1 ? 'tâches actives' : 'tâche active' };
  });

  // ---------- Activité : créées / terminées par jour ----------
  readonly trend = computed<DayCount[]>(() => this.stats()?.trend ?? []);

  readonly trendTotals = computed(() =>
    this.trend().reduce(
      (acc, d) => ({ created: acc.created + d.created, completed: acc.completed + d.completed }),
      { created: 0, completed: 0 },
    ),
  );

  /** Maximum de l'axe Y arrondi à une valeur « ronde » (1, 2, 5, 10...). */
  readonly yMax = computed(() => {
    const max = Math.max(1, ...this.trend().map((d) => Math.max(d.created, d.completed)));
    const steps = [1, 2, 4, 5, 8, 10, 15, 20, 25, 30, 40, 50, 75, 100];
    return steps.find((s) => s >= max) ?? Math.ceil(max / 50) * 50;
  });

  readonly yTicks = computed(() => {
    const max = this.yMax();
    const count = max <= 4 ? max : 4;
    return Array.from({ length: count + 1 }, (_, i) => Math.round((max / count) * i));
  });

  readonly xTicks = computed(() => {
    const data = this.trend();
    if (data.length === 0) return [];
    const every = Math.ceil(data.length / 7);
    const last = data.length - 1;
    // Espacement régulier, aligné sur le dernier jour (aujourd'hui toujours affiché, sans chevauchement)
    return data.map((d, i) => ({ i, date: d.date })).filter(({ i }) => (last - i) % every === 0);
  });

  /** Colonnes groupées : pour chaque jour, une barre « créées » et une barre « terminées ». */
  readonly columns = computed(() =>
    this.trend().map((d, i) => ({
      i,
      created: this.columnPath(i, d.created, 0),
      completed: this.columnPath(i, d.completed, 1),
    })),
  );

  readonly hovered = computed(() => {
    const i = this.hoverIndex();
    return i == null ? null : (this.trend()[i] ?? null);
  });

  // ---------- Barres ----------
  readonly priorityMax = computed(() => {
    const s = this.stats();
    return s ? Math.max(1, ...this.priorityRows.map((r) => s.byPriority[r.key])) : 1;
  });

  readonly assigneeMax = computed(() => Math.max(1, ...(this.stats()?.byAssignee ?? []).map((g) => g.total)));
  readonly projectMax = computed(() => Math.max(1, ...(this.stats()?.byProject ?? []).map((g) => g.total)));

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.getStats(this.days()).subscribe({
      next: (s) => {
        this.stats.set(s);
        this.error.set(false);
        this.loading.set(false);
        this.updatedAt.set(new Date());
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });
  }

  setDays(days: number): void {
    if (days === this.days()) return;
    this.days.set(days);
    this.hoverIndex.set(null);
    this.load();
  }

  // ---------- Géométrie du graphique d'activité ----------
  /** Largeur de la bande d'un jour. */
  band(): number {
    return (CHART_W - PAD.left - PAD.right) / Math.max(1, this.trend().length);
  }

  /** Centre horizontal de la bande d'un jour. */
  x(index: number): number {
    return PAD.left + this.band() * (index + 0.5);
  }

  bandX(index: number): number {
    return PAD.left + this.band() * index;
  }

  y(value: number): number {
    const height = CHART_H - PAD.top - PAD.bottom;
    return PAD.top + height - (value / this.yMax()) * height;
  }

  /** Barre à coins arrondis en haut, posée sur l'axe ; '' si la valeur est 0. */
  private columnPath(index: number, value: number, slot: 0 | 1): string {
    if (value <= 0) return '';
    const width = Math.min(14, Math.max(2, (this.band() - 6) / 2));
    const left = slot === 0 ? this.x(index) - width - 1 : this.x(index) + 1;
    const top = this.y(value);
    const base = this.y(0);
    const r = Math.min(4, width / 2, base - top);
    const f = (n: number) => n.toFixed(1);
    return `M${f(left)},${f(base)} V${f(top + r)} Q${f(left)},${f(top)} ${f(left + r)},${f(top)} `
      + `H${f(left + width - r)} Q${f(left + width)},${f(top)} ${f(left + width)},${f(top + r)} V${f(base)} Z`;
  }

  /** Le jour sous le pointeur est mis en évidence, avec son info-bulle. */
  onTrendMove(event: MouseEvent): void {
    const svg = event.currentTarget as SVGElement;
    const rect = svg.getBoundingClientRect();
    const n = this.trend().length;
    if (n === 0 || rect.width === 0) return;
    const viewX = ((event.clientX - rect.left) / rect.width) * CHART_W;
    const index = Math.floor((viewX - PAD.left) / this.band());
    const i = Math.min(n - 1, Math.max(0, index));
    this.hoverIndex.set(i);
    const day = this.trend()[i];
    this.showTip(event, this.formatDay(day.date), [
      { label: 'Créées', value: String(day.created), color: '#7b3fa0' },
      { label: 'Terminées', value: String(day.completed), color: STATUS_COLORS.DONE },
    ]);
  }

  onTrendLeave(): void {
    this.hoverIndex.set(null);
    this.hideTip();
  }

  // ---------- Info-bulles ----------
  showTip(event: MouseEvent, title: string, lines: Tip['lines']): void {
    const flip = event.clientX > window.innerWidth - 240;
    this.tip.set({ x: event.clientX, y: event.clientY, flip, title, lines });
  }

  hideTip(): void {
    this.tip.set(null);
  }

  groupTip(event: MouseEvent, group: GroupCount): void {
    this.showTip(event, group.name, [
      { label: 'À faire', value: String(group.todo), color: STATUS_COLORS.TODO },
      { label: 'En cours', value: String(group.inProgress), color: STATUS_COLORS.IN_PROGRESS },
      { label: 'Terminé', value: String(group.done), color: STATUS_COLORS.DONE },
    ]);
  }

  // ---------- Navigation vers la liste filtrée ----------
  openTasks(params: Record<string, string | number>): void {
    this.hideTip();
    void this.router.navigate(['/tasks'], { queryParams: params });
  }

  openGroup(kind: 'assigneeId' | 'projectId', group: GroupCount): void {
    this.openTasks({ [kind]: group.id ?? 'none' });
  }

  // ---------- Utilitaires d'affichage ----------
  percent(count: number, total: number): number {
    return total > 0 ? Math.round((count / total) * 100) : 0;
  }

  width(count: number, max: number): number {
    return max > 0 ? (count / max) * 100 : 0;
  }

  initials(name: string): string {
    return name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((part) => part[0].toUpperCase())
      .join('');
  }

  formatDay(date: string): string {
    const [y, m, d] = date.split('-').map(Number);
    const label = new Date(y, m - 1, d).toLocaleDateString('fr-FR', { weekday: 'short', day: 'numeric', month: 'short' });
    return label.charAt(0).toUpperCase() + label.slice(1);
  }

  shortDay(date: string): string {
    const [, m, d] = date.split('-');
    return `${d}/${m}`;
  }
}
