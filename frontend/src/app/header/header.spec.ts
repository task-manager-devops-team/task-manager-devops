import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../environments/environment';
import { Reminder } from '../models/reminder';
import { AuthApi } from '../services/auth-api';
import { Header } from './header';

describe('Header : rappels d’échéance (US16)', () => {
  let fixture: ComponentFixture<Header>;
  let http: HttpTestingController;
  const url = `${environment.apiUrl}/reminders`;
  const token = `x.${btoa(JSON.stringify({ sub: 'wiam@test.com', role: 'MEMBRE' }))}.y`;
  const reminders: Reminder[] = [
    { taskId: 1, title: 'Rapport', dueDate: '2026-11-30', status: 'TODO', overdue: true, reminderSent: false },
    { taskId: 2, title: 'Démo', dueDate: '2026-12-02', status: 'IN_PROGRESS', overdue: false, reminderSent: true },
  ];

  beforeEach(async () => {
    sessionStorage.clear();
    await TestBed.configureTestingModule({
      imports: [Header],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('charge mes rappels et affiche leur nombre sur la cloche', async () => {
    TestBed.inject(AuthApi).token.set(token);
    fixture = TestBed.createComponent(Header);
    fixture.detectChanges();
    await fixture.whenStable();
    http.expectOne(url).flush(reminders);
    await fixture.whenStable();
    fixture.detectChanges();

    const badge = (fixture.nativeElement as HTMLElement).querySelector('.mat-badge-content');
    expect(badge?.textContent?.trim()).toBe('2');
  });

  it('n’appelle pas l’API quand personne n’est connecté', async () => {
    fixture = TestBed.createComponent(Header);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(() => http.expectNone(url)).not.toThrow();
  });

  it('libellé : en retard, aujourd’hui ou demain', () => {
    fixture = TestBed.createComponent(Header);
    const header = fixture.componentInstance;
    const d = new Date();
    const today = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    expect(header.dueLabel(reminders[0])).toBe('En retard');
    expect(header.dueLabel({ ...reminders[1], dueDate: today })).toBe("Aujourd'hui");
    expect(header.dueLabel({ ...reminders[1], dueDate: '2999-01-01' })).toBe('Demain');
  });
});
