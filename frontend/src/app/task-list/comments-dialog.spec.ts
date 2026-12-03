import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { environment } from '../../environments/environment';
import { TaskComment } from '../models/comment';
import { Task } from '../models/task';
import { CommentsDialog } from './comments-dialog';

describe('CommentsDialog (US15)', () => {
  let fixture: ComponentFixture<CommentsDialog>;
  let http: HttpTestingController;
  const task: Task = { id: 3, title: 'Rapport', priority: 'MEDIUM', status: 'TODO' };
  const url = `${environment.apiUrl}/tasks/3/comments`;
  const comments: TaskComment[] = [
    { id: 1, taskId: 3, authorName: 'Sara', content: 'Premier avis', createdAt: '2026-12-01T09:30:00Z', canDelete: false },
    { id: 2, taskId: 3, authorName: 'Wiam', content: 'Je valide', createdAt: '2026-12-01T10:00:00Z', canDelete: true },
  ];
  const el = () => fixture.nativeElement as HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CommentsDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: task },
        { provide: MatDialogRef, useValue: { close: () => undefined } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(CommentsDialog);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function load(list: TaskComment[]): Promise<void> {
    fixture.detectChanges();
    http.expectOne(url).flush(list);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('affiche les commentaires avec leur auteur', async () => {
    await load(comments);
    expect(el().textContent).toContain('Sara');
    expect(el().textContent).toContain('Premier avis');
    expect(el().querySelectorAll('.comment').length).toBe(2);
  });

  it('montre le bouton supprimer seulement sur les commentaires autorisés', async () => {
    await load(comments);
    expect(el().querySelectorAll('button.delete').length).toBe(1);
  });

  it('affiche un message quand il n’y a aucun commentaire', async () => {
    await load([]);
    expect(el().textContent).toContain('Aucun commentaire');
  });

  it('publie un commentaire et l’ajoute à la liste', async () => {
    await load([]);
    fixture.componentInstance.draft = '  Nouveau  ';
    fixture.componentInstance.send();
    const req = http.expectOne(url);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ content: 'Nouveau' });
    req.flush({ id: 9, taskId: 3, authorName: 'Wiam', content: 'Nouveau', createdAt: '2026-12-01T11:00:00Z', canDelete: true });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(fixture.componentInstance.comments().length).toBe(1);
    expect(fixture.componentInstance.draft).toBe('');
  });

  it('explique le refus quand la suppression renvoie 403', async () => {
    await load(comments);
    fixture.componentInstance.remove(comments[0]);
    http.expectOne(`${url}/1`).flush({ message: 'interdit' }, { status: 403, statusText: 'Forbidden' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el().textContent).toContain('vos propres commentaires');
    expect(fixture.componentInstance.comments().length).toBe(2);
  });
});
