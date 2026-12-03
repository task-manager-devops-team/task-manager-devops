import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { environment } from '../../environments/environment';
import { Task } from '../models/task';
import { TaskList } from './task-list';

describe('US17 : suppression refusée (403)', () => {
  let fixture: ComponentFixture<TaskList>;
  let http: HttpTestingController;
  const url = `${environment.apiUrl}/tasks`;
  const task: Task = { id: 5, title: 'Tâche de Marwa', priority: 'LOW', status: 'TODO' };
  const opened: unknown[] = [];
  const dialogStub = {
    open: (component: unknown) => {
      opened.push(component);
      return { afterClosed: () => of(true) };
    },
  };

  beforeEach(async () => {
    opened.length = 0;
    await TestBed.configureTestingModule({
      imports: [TaskList],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    })
      .overrideProvider(MatDialog, { useValue: dialogStub })
      .compileComponents();
    fixture = TestBed.createComponent(TaskList);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne(url).flush([task]);
    await fixture.whenStable();
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('affiche un message clair et garde la tâche', async () => {
    fixture.componentInstance.remove(task);
    http.expectOne(`${url}/5`).flush({ message: 'interdit' }, { status: 403, statusText: 'Forbidden' });
    await fixture.whenStable();
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Vous ne pouvez supprimer que vos propres tâches');
    expect(fixture.componentInstance.tasks().length).toBe(1);
  });

  it('ouvre les commentaires de la tâche (US15)', () => {
    fixture.componentInstance.openComments(task);
    expect(opened.length).toBe(1);
  });
});
