import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { Category } from '../models/category';

@Component({
  selector: 'app-delete-category-dialog',
  imports: [MatButtonModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>Supprimer « {{ category.name }} » ?</h2>
    <mat-dialog-content>La catégorie est retirée des tâches. Les tâches ne sont pas supprimées.</mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button [mat-dialog-close]="false">Annuler</button>
      <button mat-flat-button [mat-dialog-close]="true">Supprimer</button>
    </mat-dialog-actions>
  `,
})
export class DeleteCategoryDialog {
  readonly category = inject<Category>(MAT_DIALOG_DATA);
}