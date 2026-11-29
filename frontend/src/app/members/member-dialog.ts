import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Member, MemberCreate, MemberRole } from '../models/member';

/** Fenêtre d'ajout (sans données) ou de modification (avec le membre à modifier). */
@Component({
  selector: 'app-member-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>{{ member ? 'Modifier le membre' : 'Ajouter un membre' }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Nom</mat-label>
          <input matInput formControlName="name" />
          @if (form.controls.name.hasError('required')) {
            <mat-error>Le nom est obligatoire.</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" />
          @if (form.controls.email.hasError('required')) {
            <mat-error>L'email est obligatoire.</mat-error>
          } @else if (form.controls.email.hasError('email')) {
            <mat-error>Email invalide.</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Rôle</mat-label>
          <mat-select formControlName="role">
            <mat-option value="MEMBRE">Membre</mat-option>
            <mat-option value="CHEF_PROJET">Chef de projet</mat-option>
          </mat-select>
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" [mat-dialog-close]="null">Annuler</button>
        <button mat-flat-button type="submit">{{ member ? 'Enregistrer' : 'Ajouter' }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: '.full { width: 100%; }',
})
export class MemberDialog {
  private readonly dialogRef = inject(MatDialogRef<MemberDialog, MemberCreate | null>);
  readonly member = inject<Member | null>(MAT_DIALOG_DATA, { optional: true });

  readonly form = inject(NonNullableFormBuilder).group({
    name: [this.member?.name ?? '', Validators.required],
    email: [this.member?.email ?? '', [Validators.required, Validators.email]],
    role: [this.member?.role ?? ('MEMBRE' as MemberRole)],
  });

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { name, email, role } = this.form.getRawValue();
    this.dialogRef.close({ name: name.trim(), email: email.trim(), role });
  }
}