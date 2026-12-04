import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { environment } from '../../environments/environment';
import { Task } from '../models/task';
import { AuthApi } from '../services/auth-api';
import { TaskList } from './task-list';

const tokenWith = (role: string) => `x.${btoa(JSON.stringify({ role }))}.y`;
const iso = (offset: number) => {
  const d = new Date();
  d.setDate(d.getDate() + offset);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};

describe('TaskList : rôles et filtres venant du tableau de bord', () => {
  let http: HttpTestingController;
  const tasks: Task[] = [
    { id: 1, title: 'En retard', priority: 'HIGH', status: 'TODO', dueDate: iso(-2), assigneeId: 2, assigneeName: 'Wiam' },
    { id: 2, title: 'Demain', priority: 'LOW', status: 'IN_PROGRESS', dueDate: iso(1) },
    { id: 3, title: 'Plus tard', priority: 'MEDIUM', status: 'TODO', dueDate: iso(10), projectId: 4, projectName: 'Taskflow' },
  ];

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([{ path: 'tasks', component: TaskList }])],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  async function open(url: string, role = 'CHEF_PROJET') {
    TestBed.inject(AuthApi).token.set(tokenWith(role));
    const harness = await RouterTestingHarness.create();
    const list = await harness.navigateByUrl(url, TaskList);
    http.expectOne(`${environment.apiUrl}/tasks`).flush(tasks);
    harness.detectChanges();
    return { list, harness };
  }

  it('le chef de projet voit « Toutes les tâches » et le filtre Responsable', async () => {
    const { harness } = await open('/tasks');
    const el = harness.routeNativeElement as HTMLElement;
    expect(el.textContent).toContain('Toutes les tâches');
    expect(el.textContent).toContain('Responsable');
  });

  it('un membre voit « Mes tâches », sans filtre Responsable', async () => {
    const { harness } = await open('/tasks', 'MEMBRE');
    const labels = [...(harness.routeNativeElement as HTMLElement).querySelectorAll('mat-label')].map((l) => l.textContent);
    expect((harness.routeNativeElement as HTMLElement).querySelector('.list-title')?.textContent).toContain('Mes tâches');
    expect(labels).not.toContain('Responsable');
  });

  it('?due=late ne garde que les tâches en retard', async () => {
    const { list } = await open('/tasks?due=late');
    expect(list.dueFilter()).toBe('late');
    expect(list.visibleTasks().map((t) => t.id)).toEqual([1]);
  });

  it("?due=soon garde les échéances d'aujourd'hui et de demain", async () => {
    const { list } = await open('/tasks?due=soon');
    expect(list.visibleTasks().map((t) => t.id)).toEqual([2]);
  });

  it('?status et ?priority préremplissent les filtres', async () => {
    const { list } = await open('/tasks?status=TODO&priority=MEDIUM');
    expect(list.statusFilter()).toBe('TODO');
    expect(list.visibleTasks().map((t) => t.id)).toEqual([3]);
  });

  it("?assigneeId=none et ?projectId=none : sans responsable, sans projet", async () => {
    const { list } = await open('/tasks?assigneeId=none');
    expect(list.visibleTasks().map((t) => t.id)).toEqual([2, 3]);
    list.assigneeFilter.set('');
    list.projectFilter.set('none');
    expect(list.visibleTasks().map((t) => t.id)).toEqual([1, 2]);
  });

  it('une valeur inconnue dans l’URL est ignorée', async () => {
    const { list } = await open('/tasks?status=PIRATE&due=hier');
    expect(list.statusFilter()).toBe('');
    expect(list.dueFilter()).toBe('');
    expect(list.visibleTasks().length).toBe(3);
  });
});
