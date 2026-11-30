import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Category, CATEGORY_COLORS, CategoryCreate } from '../models/category';

/** Fenêtre de création (sans données) ou de modification (avec la catégorie). */
@Component({
  selector: 'app-category-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>{{ category ? 'Modifier la catégorie' : 'Nouvelle catégorie' }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Nom</mat-label>
          <input matInput formControlName="name" />
          @if (form.controls.name.hasError('maxlength')) {
            <mat-error>40 caractères maximum.</mat-error>
          } @else {
            <mat-error>Le nom est obligatoire.</mat-error>
          }
        </mat-form-field>

        <p class="label">Couleur</p>
        <div class="swatches" role="radiogroup" aria-label="Couleur">
          @for (c of colors; track c) {
            <button
              type="button"
              class="swatch"
              role="radio"
              [attr.aria-checked]="form.controls.color.value === c"
              [attr.aria-label]="c"
              [class.selected]="form.controls.color.value === c"
              [style.background]="c"
              (click)="form.controls.color.setValue(c)"
            ></button>
          }
        </div>

        <p class="label">Aperçu</p>
        <span class="chip" [style.background]="form.controls.color.value">{{ form.controls.name.value || 'Catégorie' }}</span>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" [mat-dialog-close]="null">Annuler</button>
        <button mat-flat-button type="submit">{{ category ? 'Enregistrer' : 'Créer' }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .full { width: 100%; }
    .label { margin: 4px 0 8px; color: #6b5a6e; font-size: 0.9rem; }
    .swatches { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 12px; }
    .swatch { width: 30px; height: 30px; border-radius: 50%; border: 3px solid transparent; cursor: pointer; }
    .swatch.selected { border-color: #2a2230; box-shadow: 0 0 0 2px #fff inset; }
    .chip { display: inline-block; padding: 4px 12px; border-radius: 999px; color: #fff; font-weight: 600; font-size: 0.85rem; }
  `,
})
export class CategoryDialog {
  private readonly dialogRef = inject(MatDialogRef<CategoryDialog, CategoryCreate | null>);
  readonly category = inject<Category | null>(MAT_DIALOG_DATA, { optional: true });
  readonly colors = CATEGORY_COLORS;

  readonly form = inject(NonNullableFormBuilder).group({
    name: [this.category?.name ?? '', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(40)]],
    color: [this.category?.color ?? CATEGORY_COLORS[0]],
  });

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { name, color } = this.form.getRawValue();
    this.dialogRef.close({ name: name.trim(), color });
  }
}