import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';
import { environment } from '../../environments/environment';
import { Project } from '../models/project';
import { Task } from '../models/task';
import { TaskForm } from '../task-form/task-form';
import { TaskList } from '../task-list/task-list';
import { Projects } from './projects';

const url = `${environment.apiUrl}/projects`;
const projects: Project[] = [
  { id: 1, name: 'Taskflow', description: 'Application', taskCount: 2 },
  { id: 2, name: 'Pipeline CI/CD', description: null, taskCount: 1 },
];
const tasks: Task[] = [
  { id: 1, title: 'Page Projets', priority: 'HIGH', status: 'TODO', projectId: 1, projectName: 'Taskflow' },
  { id: 2, title: 'Scan Trivy', priority: 'LOW', status: 'DONE', projectId: 2, projectName: 'Pipeline CI/CD' },
  { id: 3, title: 'Tests', priority: 'MEDIUM', status: 'TODO', projectId: 1, projectName: 'Taskflow' },
  { id: 4, title: 'Sans projet', priority: 'LOW', status: 'TODO', projectId: null },
];

describe('US13 : gérer les projets', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'tasks', component: TaskList }]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function createPage() {
    const fixture = TestBed.createComponent(Projects);
    fixture.detectChanges();
    http.expectOne(url).flush(projects);
    fixture.detectChanges();
    return fixture;
  }

  it('affiche les projets avec leur nombre de tâches', () => {
    const fixture = createPage();
    expect(fixture.nativeElement.querySelectorAll('tr[mat-row]').length).toBe(2);
    expect(fixture.nativeElement.textContent).toContain('Pipeline CI/CD');
  });

  it('crée un projet avec POST /projects', () => {
    const fixture = createPage();
    fixture.componentInstance.create({ name: 'Rapport', description: null });
    const req = http.expectOne(url);
    expect(req.request.method).toBe('POST');
    req.flush({ id: 3, name: 'Rapport', description: null, taskCount: 0 });
    expect(fixture.componentInstance.projects().map((p) => p.id)).toEqual([1, 2, 3]);
  });

  it('renomme un projet avec PUT /projects/:id', () => {
    const fixture = createPage();
    fixture.componentInstance.update(projects[1], { name: 'CI/CD', description: null });
    const req = http.expectOne(`${url}/2`);
    expect(req.request.method).toBe('PUT');
    req.flush({ ...projects[1], name: 'CI/CD' });
    expect(fixture.componentInstance.projects()[1].name).toBe('CI/CD');
  });

  it('supprime un projet avec DELETE /projects/:id', () => {
    const fixture = createPage();
    fixture.componentInstance.remove(projects[0]);
    const req = http.expectOne(`${url}/1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    expect(fixture.componentInstance.projects().map((p) => p.id)).toEqual([2]);
  });

  it('affiche un message clair si le nom existe déjà (409)', () => {
    const fixture = createPage();
    fixture.componentInstance.create({ name: 'Taskflow', description: null });
    http.expectOne(url).flush(null, { status: 409, statusText: 'Conflict' });
    expect(fixture.componentInstance.actionError()).toContain('déjà ce nom');
  });

  it('la liste des tâches filtre par projet', () => {
    const fixture = TestBed.createComponent(TaskList);
    fixture.detectChanges();
    http.expectOne(`${environment.apiUrl}/tasks`).flush(tasks);
    const list = fixture.componentInstance;
    expect(list.projects().map((p) => p.name)).toEqual(['Taskflow', 'Pipeline CI/CD']);
    list.projectFilter.set(1);
    expect(list.visibleTasks().map((t) => t.id)).toEqual([1, 3]);
  });

  it("?projectId= dans l'URL préremplit le filtre projet", async () => {
    const harness = await RouterTestingHarness.create();
    const list = await harness.navigateByUrl('/tasks?projectId=2', TaskList);
    http.expectOne(`${environment.apiUrl}/tasks`).flush(tasks);
    expect(list.projectFilter()).toBe(2);
    expect(list.visibleTasks().map((t) => t.id)).toEqual([2]);
  });

  it('le formulaire de tâche envoie le projet choisi', () => {
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(TaskForm);
    fixture.detectChanges();
    http.expectOne(url).flush(projects);
    http.expectOne(`${environment.apiUrl}/categories`).flush([]);
    http.expectOne(`${environment.apiUrl}/users`).flush([]);
    const form = fixture.componentInstance;
    form.form.patchValue({ title: 'Nouvelle tâche', projectId: 2 });
    form.submit();
    const req = http.expectOne(`${environment.apiUrl}/tasks`);
    expect(req.request.body.projectId).toBe(2);
    req.flush({ id: 9, title: 'Nouvelle tâche', priority: 'MEDIUM', status: 'TODO', projectId: 2 });
  });
});