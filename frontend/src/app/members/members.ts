import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { Member, MemberCreate, MemberRole } from '../models/member';
import { AuthApi } from '../services/auth-api';
import { MemberApi } from '../services/member-api';
import { MemberDialog } from './member-dialog';
import { RemoveMemberDialog } from './remove-member-dialog';

@Component({
  selector: 'app-members',
  imports: [MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule, MatTableModule],
  templateUrl: './members.html',
  styleUrl: './members.css',
})
export class Members implements OnInit {
  private readonly api = inject(MemberApi);
  private readonly dialog = inject(MatDialog);

  readonly isManager = inject(AuthApi).isProjectManager;
  readonly roleLabels: Record<MemberRole, string> = {
    CHEF_PROJET: 'Chef de projet',
    MEMBRE: 'Membre',
  };

  readonly members = signal<Member[]>([]);
  readonly loading = signal(true);
  readonly error = signal(false);
  /** Message affiché après une action refusée ou en échec. */
  readonly actionError = signal<string | null>(null);

  ngOnInit(): void {
    this.api.getMembers().subscribe({
      next: (members) => {
        this.members.set(members);
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });
  }

  columns(): string[] {
    const base = ['name', 'email', 'role', 'status'];
    return this.isManager() ? [...base, 'actions'] : base;
  }

  roleLabel(role: MemberRole): string {
    return this.roleLabels[role];
  }

  openAdd(): void {
    this.dialog
      .open(MemberDialog, { width: '420px' })
      .afterClosed()
      .subscribe((data: MemberCreate | null | undefined) => {
        if (data) this.add(data);
      });
  }

  add(data: MemberCreate): void {
    this.actionError.set(null);
    this.api.addMember(data).subscribe({
      next: (created) => this.members.update((list) => [...list, created]),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, "L'ajout")),
    });
  }

  openEdit(member: Member): void {
    this.dialog
      .open(MemberDialog, { data: member, width: '420px' })
      .afterClosed()
      .subscribe((data: MemberCreate | null | undefined) => {
        if (data) this.update(member, data);
      });
  }

  update(member: Member, data: MemberCreate): void {
    this.actionError.set(null);
    this.api.updateMember(member.id, data).subscribe({
      next: (updated) => this.replace(updated),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'La modification')),
    });
  }

  toggleActive(member: Member): void {
    this.actionError.set(null);
    this.api.setActive(member.id, !member.active).subscribe({
      next: (updated) => this.replace(updated),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'Le changement de statut')),
    });
  }

  confirmRemove(member: Member): void {
    this.dialog
      .open(RemoveMemberDialog, { data: member, width: '380px' })
      .afterClosed()
      .subscribe((confirmed: boolean | undefined) => {
        if (confirmed) this.remove(member);
      });
  }

  remove(member: Member): void {
    this.actionError.set(null);
    this.api.removeMember(member.id).subscribe({
      next: () => this.members.update((list) => list.filter((m) => m.id !== member.id)),
      error: (e: { status?: number }) => this.actionError.set(this.messageFor(e.status, 'Le retrait')),
    });
  }

  private replace(updated: Member): void {
    this.members.update((list) => list.map((m) => (m.id === updated.id ? updated : m)));
  }

  private messageFor(status: number | undefined, action: string): string {
    if (status === 403) return 'Seul le chef de projet peut modifier la liste des membres.';
    if (status === 409) return 'Cet email est déjà utilisé par un membre.';
    if (status === 400) return 'Action impossible sur votre propre compte.';
    return `${action} a échoué. Réessayez.`;
  }
}