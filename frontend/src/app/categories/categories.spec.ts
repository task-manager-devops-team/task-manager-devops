import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';
import { environment } from '../../environments/environment';
import { Category } from '../models/category';
import { Task } from '../models/task';
import { TaskForm } from '../task-form/task-form';
import { TaskList } from '../task-list/task-list';
import { Categories } from './categories';

const url = `${environment.apiUrl}/categories`;
const bug = { id: 1, name: 'Bug', color: '#d32f2f' };
const doc = { id: 2, name: 'Documentation', color: '#1565c0' };
const categories: Category[] = [
  { ...bug, taskCount: 2 },
  { ...doc, taskCount: 1 },
];
const tasks: Task[] = [
  { id: 1, title: 'Corriger le login', priority: 'HIGH', status: 'TODO', categoryIds: [1], categories: [bug] },
  { id: 2, title: 'README', priority: 'LOW', status: 'TODO', categoryIds: [2], categories: [doc] },
  { id: 3, title: 'Bug du README', priority: 'MEDIUM', status: 'TODO', categoryIds: [1, 2], categories: [bug, doc] },
  { id: 4, title: 'Sans catégorie', priority: 'LOW', status: 'TODO', categoryIds: [], categories: [] },
];

describe('US14 : classer les tâches par catégories', () => {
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
    const fixture = TestBed.createComponent(Categories);
    fixture.detectChanges();
    http.expectOne(url).flush(categories);
    fixture.detectChanges();
    return fixture;
  }

  it('affiche les catégories avec leur couleur', () => {
    const fixture = createPage();
    const chips = fixture.nativeElement.querySelectorAll('.chip');
    expect(chips.length).toBe(2);
    expect(chips[0].textContent).toContain('Bug');
    expect(chips[0].style.background).not.toBe('');
  });

  it('crée une catégorie avec un nom et une couleur', () => {
    const fixture = createPage();
    fixture.componentInstance.create({ name: 'CI/CD', color: '#7b3fa0' });
    const req = http.expectOne(url);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ name: 'CI/CD', color: '#7b3fa0' });
    req.flush({ id: 3, name: 'CI/CD', color: '#7b3fa0', taskCount: 0 });
    expect(fixture.componentInstance.categories().map((c) => c.id)).toEqual([1, 2, 3]);
  });

  it('modifie une catégorie avec PUT /categories/:id', () => {
    const fixture = createPage();
    fixture.componentInstance.update(categories[1], { name: 'Doc', color: '#00838f' });
    const req = http.expectOne(`${url}/2`);
    expect(req.request.method).toBe('PUT');
    req.flush({ ...categories[1], name: 'Doc', color: '#00838f' });
    expect(fixture.componentInstance.categories()[1].name).toBe('Doc');
  });

  it('supprime une catégorie avec DELETE /categories/:id', () => {
    const fixture = createPage();
    fixture.componentInstance.remove(categories[0]);
    const req = http.expectOne(`${url}/1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    expect(fixture.componentInstance.categories().map((c) => c.id)).toEqual([2]);
  });

  it('affiche un message clair si le nom existe déjà (409)', () => {
    const fixture = createPage();
    fixture.componentInstance.create({ name: 'Bug', color: '#d32f2f' });
    http.expectOne(url).flush(null, { status: 409, statusText: 'Conflict' });
    expect(fixture.componentInstance.actionError()).toContain('déjà ce nom');
  });

  it('la liste des tâches affiche les catégories et filtre par catégorie', () => {
    const fixture = TestBed.createComponent(TaskList);
    fixture.detectChanges();
    http.expectOne(`${environment.apiUrl}/tasks`).flush(tasks);
    fixture.detectChanges();
    const list = fixture.componentInstance;
    expect(list.categories().map((c) => c.name)).toEqual(['Bug', 'Documentation']);
    expect(fixture.nativeElement.querySelectorAll('.chips .chip').length).toBe(4);
    list.categoryFilter.set(1);
    expect(list.visibleTasks().map((t) => t.id)).toEqual([1, 3]);
  });

  it("?categoryId= dans l'URL préremplit le filtre catégorie", async () => {
    const harness = await RouterTestingHarness.create();
    const list = await harness.navigateByUrl('/tasks?categoryId=2', TaskList);
    http.expectOne(`${environment.apiUrl}/tasks`).flush(tasks);
    expect(list.categoryFilter()).toBe(2);
    expect(list.visibleTasks().map((t) => t.id)).toEqual([2, 3]);
  });

  it('le formulaire de tâche envoie plusieurs catégories', () => {
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(TaskForm);
    fixture.detectChanges();
    http.expectOne(`${environment.apiUrl}/projects`).flush([]);
    http.expectOne(url).flush(categories);
    http.expectOne(`${environment.apiUrl}/users`).flush([]);
    const form = fixture.componentInstance;
    form.form.patchValue({ title: 'Nouvelle tâche', categoryIds: [1, 2] });
    form.submit();
    const req = http.expectOne(`${environment.apiUrl}/tasks`);
    expect(req.request.body.categoryIds).toEqual([1, 2]);
    req.flush({ id: 9, title: 'Nouvelle tâche', priority: 'MEDIUM', status: 'TODO', categoryIds: [1, 2] });
  });
});