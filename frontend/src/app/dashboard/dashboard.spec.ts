import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { environment } from '../../environments/environment';
import { Stats } from '../models/stats';
import { Dashboard } from './dashboard';

describe('Dashboard', () => {
  let fixture: ComponentFixture<Dashboard>;
  let http: HttpTestingController;
  const url = `${environment.apiUrl}/stats`;
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? '';

  const team: Stats = {
    scope: 'TEAM',
    total: 4,
    overdue: 1,
    dueSoon: 2,
    byStatus: { TODO: 1, IN_PROGRESS: 1, DONE: 2 },
    byPriority: { LOW: 1, MEDIUM: 2, HIGH: 1 },
    byAssignee: [
      { id: 2, name: 'Wiam', total: 3, todo: 1, inProgress: 1, done: 1 },
      { id: null, name: 'Non assigné', total: 1, todo: 0, inProgress: 0, done: 1 },
    ],
    byProject: [{ id: 1, name: 'Taskflow', total: 4, todo: 1, inProgress: 1, done: 2 }],
    trend: [
      { date: '2026-12-01', created: 2, completed: 0 },
      { date: '2026-12-02', created: 1, completed: 1 },
      { date: '2026-12-03', created: 0, completed: 3 },
    ],
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  async function flush(stats: Stats): Promise<void> {
    const req = http.expectOne((r) => r.url === url);
    expect(req.request.params.get('days')).toBe('14');
    req.flush(stats);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it("charge /stats sur 14 jours et calcule le taux d'avancement", async () => {
    await flush(team);
    expect(fixture.componentInstance.rate()).toBe(50);
    expect(text()).toContain('En retard');
    expect(text()).toContain('Charge par membre');
    expect(text()).toContain('Wiam');
  });

  it('affiche une erreur si /stats échoue', async () => {
    http.expectOne((r) => r.url === url).flush('', { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(fixture.componentInstance.error()).toBe(true);
    expect(text()).toContain('Impossible de charger');
  });

  it('change la période de la courbe', async () => {
    await flush(team);
    fixture.componentInstance.setDays(30);
    const req = http.expectOne((r) => r.url === url);
    expect(req.request.params.get('days')).toBe('30');
    req.flush({ ...team, trend: [] });
  });

  it('calcule les totaux et le maximum de la courbe', async () => {
    await flush(team);
    const dashboard = fixture.componentInstance;
    expect(dashboard.trendTotals()).toEqual({ created: 3, completed: 4 });
    expect(dashboard.yMax()).toBe(4);
    expect(dashboard.donut().map((s) => s.key)).toEqual(['TODO', 'IN_PROGRESS', 'DONE']);
  });

  it('un clic ouvre la liste filtrée', async () => {
    await flush(team);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const dashboard = fixture.componentInstance;
    dashboard.openTasks({ status: 'DONE' });
    expect(navigate).toHaveBeenCalledWith(['/tasks'], { queryParams: { status: 'DONE' } });
    dashboard.openGroup('assigneeId', team.byAssignee[1]);
    expect(navigate).toHaveBeenLastCalledWith(['/tasks'], { queryParams: { assigneeId: 'none' } });
  });

  it("un membre ne voit pas la charge de l'équipe", async () => {
    await flush({ ...team, scope: 'MINE', byAssignee: [] });
    expect(text()).toContain('Vos tâches');
    expect(text()).not.toContain('Charge par membre');
  });
});
