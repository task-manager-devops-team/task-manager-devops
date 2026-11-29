import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Project, ProjectCreate } from '../models/project';

/** Fenêtre de création (sans données) ou de modification (avec le projet à renommer). */
@Component({
  selector: 'app-project-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>{{ project ? 'Modifier le projet' : 'Nouveau projet' }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Nom</mat-label>
          <input matInput formControlName="name" />
          @if (form.controls.name.hasError('maxlength')) {
            <mat-error>80 caractères maximum.</mat-error>
          } @else {
            <mat-error>Le nom est obligatoire.</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Description</mat-label>
          <textarea matInput rows="3" formControlName="description"></textarea>
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" [mat-dialog-close]="null">Annuler</button>
        <button mat-flat-button type="submit">{{ project ? 'Enregistrer' : 'Créer' }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: '.full { width: 100%; }',
})
export class ProjectDialog {
  private readonly dialogRef = inject(MatDialogRef<ProjectDialog, ProjectCreate | null>);
  readonly project = inject<Project | null>(MAT_DIALOG_DATA, { optional: true });

  readonly form = inject(NonNullableFormBuilder).group({
    name: [this.project?.name ?? '', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    description: [this.project?.description ?? ''],
  });

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { name, description } = this.form.getRawValue();
    this.dialogRef.close({ name: name.trim(), description: description.trim() || null });
  }
}