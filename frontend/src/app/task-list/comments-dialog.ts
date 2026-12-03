import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { TaskComment } from '../models/comment';
import { Task } from '../models/task';
import { CommentApi } from '../services/comment-api';

export const COMMENT_MAX_LENGTH = 1000;

/** US15 : lire, écrire et supprimer les commentaires d'une tâche. */
@Component({
  selector: 'app-comments-dialog',
  imports: [
    DatePipe,
    FormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
  ],
  template: `
    <h2 mat-dialog-title>Commentaires · {{ task.title }}</h2>
    <mat-dialog-content>
      @if (loading()) {
        <div class="state"><mat-spinner [diameter]="28"></mat-spinner></div>
      } @else if (loadError()) {
        <p class="error">Impossible de charger les commentaires.</p>
      } @else if (comments().length === 0) {
        <p class="empty">Aucun commentaire pour l'instant.</p>
      } @else {
        <ul class="comments">
          @for (c of comments(); track c.id) {
            <li class="comment">
              <div class="meta">
                <span class="author">{{ c.authorName }}</span>
                <span class="date">{{ c.createdAt | date: 'dd/MM/yyyy à HH:mm' }}</span>
                @if (c.canDelete) {
                  <button mat-icon-button type="button" class="delete" (click)="remove(c)" aria-label="Supprimer le commentaire">
                    <mat-icon>delete</mat-icon>
                  </button>
                }
              </div>
              <p class="content">{{ c.content }}</p>
            </li>
          }
        </ul>
      }

      @if (actionError()) {
        <p class="error">{{ actionError() }}</p>
      }

      <mat-form-field appearance="outline" class="full" subscriptSizing="dynamic">
        <mat-label>Votre commentaire</mat-label>
        <textarea matInput rows="3" [maxlength]="maxLength" [(ngModel)]="draft" name="draft"></textarea>
        <mat-hint align="end">{{ draft.length }} / {{ maxLength }}</mat-hint>
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close type="button">Fermer</button>
      <button mat-flat-button type="button" [disabled]="!draft.trim() || sending()" (click)="send()">Publier</button>
    </mat-dialog-actions>
  `,
  styles: `
    .full { width: 100%; margin-top: 8px; }
    .state { display: flex; justify-content: center; padding: 16px; }
    .empty { color: #8a7a8c; }
    .error { color: #b3261e; }
    .comments { list-style: none; margin: 0; padding: 0; max-height: 320px; overflow-y: auto; }
    .comment { padding: 8px 0; border-bottom: 1px solid var(--tf-border, #efdcdf); }
    .meta { display: flex; align-items: center; gap: 8px; }
    .author { font-weight: 700; color: var(--tf-purple-dark, #5f2a85); }
    .date { font-size: 0.8rem; color: #8a7a8c; }
    .delete { margin-left: auto; }
    .content { margin: 4px 0 0; white-space: pre-wrap; word-break: break-word; }
  `,
})
export class CommentsDialog implements OnInit {
  readonly task = inject<Task>(MAT_DIALOG_DATA);
  private readonly api = inject(CommentApi);

  readonly maxLength = COMMENT_MAX_LENGTH;
  readonly comments = signal<TaskComment[]>([]);
  readonly loading = signal(true);
  readonly loadError = signal(false);
  readonly sending = signal(false);
  readonly actionError = signal<string | null>(null);
  draft = '';

  ngOnInit(): void {
    this.api.list(this.task.id).subscribe({
      next: (comments) => {
        this.comments.set(comments);
        this.loading.set(false);
      },
      error: () => {
        this.loadError.set(true);
        this.loading.set(false);
      },
    });
  }

  send(): void {
    const content = this.draft.trim();
    if (!content) return;
    this.sending.set(true);
    this.actionError.set(null);
    this.api.add(this.task.id, content).subscribe({
      next: (comment) => {
        this.comments.update((list) => [...list, comment]);
        this.draft = '';
        this.sending.set(false);
      },
      error: () => {
        this.actionError.set("Le commentaire n'a pas pu être publié. Réessayez.");
        this.sending.set(false);
      },
    });
  }

  remove(comment: TaskComment): void {
    this.actionError.set(null);
    this.api.remove(this.task.id, comment.id).subscribe({
      next: () => this.comments.update((list) => list.filter((c) => c.id !== comment.id)),
      error: (e: { status?: number }) =>
        this.actionError.set(
          e.status === 403
            ? 'Vous ne pouvez supprimer que vos propres commentaires.'
            : "Le commentaire n'a pas pu être supprimé. Réessayez.",
        ),
    });
  }
}
