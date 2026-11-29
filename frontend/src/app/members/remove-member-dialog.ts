import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { Member } from '../models/member';

@Component({
  selector: 'app-remove-member-dialog',
  imports: [MatButtonModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>Retirer {{ member.name }} ?</h2>
    <mat-dialog-content>Ses tâches resteront dans la liste, sans responsable.</mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button [mat-dialog-close]="false">Annuler</button>
      <button mat-flat-button [mat-dialog-close]="true">Retirer</button>
    </mat-dialog-actions>
  `,
})
export class RemoveMemberDialog {
  readonly member = inject<Member>(MAT_DIALOG_DATA);
}