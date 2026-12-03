import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatBadgeModule } from '@angular/material/badge';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter, map } from 'rxjs';
import { Reminder } from '../models/reminder';
import { AuthApi } from '../services/auth-api';
import { ReminderApi } from '../services/reminder-api';
import { ConfirmDialog } from './confirm-dialog';

/** Date du jour au format AAAA-MM-JJ (heure locale). */
function todayIso(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

const AUTH_PAGES = ['/login', '/register', '/forgot-password', '/reset-password'];

@Component({
  selector: 'app-header',
  imports: [DatePipe, RouterLink, MatBadgeModule, MatButtonModule, MatDialogModule, MatIconModule, MatMenuModule],
  templateUrl: './header.html',
  styleUrl: './header.css',
})
export class Header {
  readonly auth = inject(AuthApi);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly reminderApi = inject(ReminderApi);

  /** US16 : mes tâches dues dans les 24 h ou en retard (cloche de l'entête). */
  readonly reminders = signal<Reminder[]>([]);

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );

  readonly visible = computed(
    () => this.auth.isAuthenticated() && !AUTH_PAGES.some((page) => this.url().startsWith(page)),
  );

  constructor() {
    // Recharge les rappels à chaque changement de page, quand l'utilisateur est connecté.
    effect(() => {
      this.url();
      if (this.visible()) this.loadReminders();
    });
  }

  loadReminders(): void {
    this.reminderApi.getMine().subscribe({
      next: (reminders) => this.reminders.set(reminders),
      error: () => this.reminders.set([]),
    });
  }

  dueLabel(reminder: Reminder): string {
    if (reminder.overdue) return 'En retard';
    return reminder.dueDate === todayIso() ? "Aujourd'hui" : 'Demain';
  }

  logout(): void {
    this.dialog
      .open(ConfirmDialog)
      .afterClosed()
      .subscribe((confirmed) => {
        if (confirmed) {
          this.auth.logoutRemote().subscribe(() => this.router.navigate(['/login']));
        }
      });
  }
}