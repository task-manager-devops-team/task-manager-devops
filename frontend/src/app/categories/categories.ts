import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { Category, CategoryCreate } from '../models/category';
import { CategoryApi } from '../services/category-api';
import { CategoryDialog } from './category-dialog';
import { DeleteCategoryDialog } from './delete-category-dialog';

@Component({
  selector: 'app-categories',
  imports: [RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule, MatTableModule],
  templateUrl: './categories.html',
  styleUrl: './categories.css',
})
export class Categories implements OnInit {
  private readonly api = inject(CategoryApi);
  private readonly dialog = inject(MatDialog);

  readonly columns = ['name', 'taskCount', 'actions'];
  readonly categories = signal<Category[]>([]);
  readonly loading = signal(true);
  readonly error = signal(false);
  /** Message affiché après une action en échec. */
  readonly actionError = signal<string | null>(null);

  ngOnInit(): void {
    this.api.getCategories().subscribe({
      next: (categories) => {
        this.categories.set(categories);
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
      .open(CategoryDialog, { width: '420px' })
      .afterClosed()
      .subscribe((data: CategoryCreate | null | undefined) => {
        if (data) this.create(data);
      });
  }

  create(data: CategoryCreate): void {
    this.actionError.set(null);
    this.api.createCategory(data).subscribe({
      next: (created) => this.categories.update((list) => [...list, created]),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'La création')),
    });
  }

  openEdit(category: Category): void {
    this.dialog
      .open(CategoryDialog, { data: category, width: '420px' })
      .afterClosed()
      .subscribe((data: CategoryCreate | null | undefined) => {
        if (data) this.update(category, data);
      });
  }

  update(category: Category, data: CategoryCreate): void {
    this.actionError.set(null);
    this.api.updateCategory(category.id, data).subscribe({
      next: (updated) => this.categories.update((list) => list.map((c) => (c.id === updated.id ? updated : c))),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'La modification')),
    });
  }

  confirmDelete(category: Category): void {
    this.dialog
      .open(DeleteCategoryDialog, { data: category, width: '400px' })
      .afterClosed()
      .subscribe((confirmed: boolean | undefined) => {
        if (confirmed) this.remove(category);
      });
  }

  remove(category: Category): void {
    this.actionError.set(null);
    this.api.deleteCategory(category.id).subscribe({
      next: () => this.categories.update((list) => list.filter((c) => c.id !== category.id)),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'La suppression')),
    });
  }

  private messageFor(status: number | undefined, action: string): string {
    if (status === 409) return 'Une catégorie porte déjà ce nom.';
    return `${action} a échoué. Réessayez.`;
  }
}