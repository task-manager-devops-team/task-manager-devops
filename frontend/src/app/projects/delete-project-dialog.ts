import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { Project } from '../models/project';

@Component({
  selector: 'app-delete-project-dialog',
  imports: [MatButtonModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>Supprimer « {{ project.name }} » ?</h2>
    <mat-dialog-content>Ses tâches ne sont pas supprimées : elles deviennent sans projet.</mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button [mat-dialog-close]="false">Annuler</button>
      <button mat-flat-button [mat-dialog-close]="true">Supprimer</button>
    </mat-dialog-actions>
  `,
})
export class DeleteProjectDialog {
  readonly project = inject<Project>(MAT_DIALOG_DATA);
}