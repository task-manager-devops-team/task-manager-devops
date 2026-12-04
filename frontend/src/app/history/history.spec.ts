import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { environment } from '../../environments/environment';
import { HistoryEvent } from '../models/history';
import { AuthApi } from '../services/auth-api';
import { HistoryApi } from '../services/history-api';
import { TaskList } from '../task-list/task-list';
import { HistoryPage } from './history';

const url = `${environment.apiUrl}/history`;
const tokenWith = (role: string) => `x.${btoa(JSON.stringify({ role }))}.y`;
const events: HistoryEvent[] = [
  { id: 4, taskId: 3, taskTitle: 'Scan Trivy', action: 'STATUS_CHANGED', actor: 'Wiam', at: '2026-11-29T21:40:00Z', from: 'TODO', to: 'IN_PROGRESS' },
  { id: 3, taskId: 3, taskTitle: 'Scan Trivy', action: 'ASSIGNED', actor: 'Marwa', at: '2026-11-29T20:10:00Z', from: null, to: 'Wiam' },
  { id: 2, taskId: 1, taskTitle: 'README', action: 'UPDATED', actor: 'Marwa', at: '2026-11-28T09:00:00Z', from: null, to: 'title,priority' },
  { id: 1, taskId: 1, taskTitle: 'README', action: 'CREATED', actor: 'Marwa', at: '2026-11-27T08:00:00Z', from: null, to: null },
];

describe("US12 : historique des changements", () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'history', component: HistoryPage }]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function createPage() {
    const fixture = TestBed.createComponent(HistoryPage);
    fixture.detectChanges();
    http.expectOne(url).flush(events);
    fixture.detectChanges();
    return fixture;
  }

  it("affiche l'auteur, l'action et la date de chaque événement", () => {
    const fixture = createPage();
    const rows = fixture.nativeElement.querySelectorAll('tr[mat-row]');
    expect(rows.length).toBe(4);
    expect(rows[0].textContent).toContain('Wiam');
    expect(rows[0].textContent).toContain('Statut');
    expect(rows[0].textContent).toContain('29/11/2026');
  });

  it('décrit clairement chaque action', () => {
    const page = createPage().componentInstance;
    expect(page.describe(events[0])).toBe('À faire → En cours');
    expect(page.describe(events[1])).toBe('Non assigné → Wiam');
    expect(page.describe(events[2])).toBe('Champs : titre, priorité');
    expect(page.describe(events[3])).toBe('—');
  });

  it("filtre par type d'action", () => {
    const page = createPage().componentInstance;
    page.actionFilter.set('ASSIGNED');
    expect(page.visibleEvents().map((e) => e.id)).toEqual([3]);
  });

  it("?taskId= dans l'URL ne charge que l'historique de cette tâche", async () => {
    const harness = await RouterTestingHarness.create();
    const page = await harness.navigateByUrl('/history?taskId=3', HistoryPage);
    const req = http.expectOne((r) => r.url === url);
    expect(req.request.params.get('taskId')).toBe('3');
    req.flush(events.slice(0, 2));
    expect(page.taskId).toBe(3);
    expect(page.taskTitle()).toBe('Scan Trivy');
  });

  it('affiche un message clair si le serveur répond 403', () => {
    const fixture = TestBed.createComponent(HistoryPage);
    fixture.detectChanges();
    http.expectOne(url).flush(null, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('réservé au chef de projet');
  });

  it("getHistory sans taskId n'envoie aucun paramètre", () => {
    TestBed.inject(HistoryApi).getHistory().subscribe();
    const req = http.expectOne(url);
    expect(req.request.params.keys()).toEqual([]);
    req.flush([]);
  });

  it('le chef de projet a un lien Historique sur chaque tâche', () => {
    TestBed.inject(AuthApi).token.set(tokenWith('CHEF_PROJET'));
    const fixture = TestBed.createComponent(TaskList);
    fixture.detectChanges();
    http
      .expectOne(`${environment.apiUrl}/tasks`)
      .flush([{ id: 7, title: 'Tâche', priority: 'LOW', status: 'TODO' }]);
    fixture.detectChanges();
    // Le lien est dans le menu « Plus d'actions » de la ligne
    (fixture.nativeElement.querySelector('button[aria-label="Plus d\'actions"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    const link = document.querySelector('a[href="/history?taskId=7"]');
    expect(link?.textContent).toContain('Historique');
  });
});