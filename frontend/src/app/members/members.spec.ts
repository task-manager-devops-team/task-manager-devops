import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { environment } from '../../environments/environment';
import { Member } from '../models/member';
import { AuthApi } from '../services/auth-api';
import { MemberApi } from '../services/member-api';
import { Members } from './members';

const tokenWith = (role: string) => `x.${btoa(JSON.stringify({ role }))}.y`;
const url = `${environment.apiUrl}/members`;
const members: Member[] = [
  { id: 1, name: 'Marwa', email: 'marwa@test.com', role: 'CHEF_PROJET', active: true },
  { id: 2, name: 'Wiam', email: 'wiam@test.com', role: 'MEMBRE', active: true },
];

describe('US9 : gérer les membres', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function createPage(role: string) {
    TestBed.inject(AuthApi).token.set(tokenWith(role));
    const fixture = TestBed.createComponent(Members);
    fixture.detectChanges();
    http.expectOne(url).flush(members);
    fixture.detectChanges();
    return fixture;
  }

  it('affiche la liste des membres avec leur statut', () => {
    const fixture = createPage('MEMBRE');
    const rows = fixture.nativeElement.querySelectorAll('tr[mat-row]');
    expect(rows.length).toBe(2);
    expect(fixture.nativeElement.textContent).toContain('wiam@test.com');
    expect(fixture.nativeElement.textContent).toContain('Actif');
  });

  it('un membre ne voit ni le bouton Ajouter ni la colonne Actions', () => {
    const fixture = createPage('MEMBRE');
    expect(fixture.nativeElement.textContent).not.toContain('Ajouter un membre');
    expect(fixture.componentInstance.columns()).not.toContain('actions');
  });

  it('le chef de projet voit le bouton Ajouter et la colonne Actions', () => {
    const fixture = createPage('CHEF_PROJET');
    expect(fixture.nativeElement.textContent).toContain('Ajouter un membre');
    expect(fixture.componentInstance.columns()).toContain('actions');
  });

  it('ajoute le membre créé à la liste', () => {
    const fixture = createPage('CHEF_PROJET');
    fixture.componentInstance.add({ name: 'Sara', email: 'sara@test.com', role: 'MEMBRE' });
    const req = http.expectOne(url);
    expect(req.request.method).toBe('POST');
    req.flush({ id: 3, name: 'Sara', email: 'sara@test.com', role: 'MEMBRE', active: true });
    expect(fixture.componentInstance.members().map((m) => m.id)).toEqual([1, 2, 3]);
  });

  it('modifie un membre avec PUT /members/:id', () => {
    const fixture = createPage('CHEF_PROJET');
    const changes = { name: 'Wiam E.', email: 'wiam@test.com', role: 'CHEF_PROJET' as const };
    fixture.componentInstance.update(members[1], changes);
    const req = http.expectOne(`${url}/2`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(changes);
    req.flush({ ...members[1], ...changes });
    expect(fixture.componentInstance.members()[1].name).toBe('Wiam E.');
  });

  it('désactive un membre avec PATCH /members/:id', () => {
    const fixture = createPage('CHEF_PROJET');
    fixture.componentInstance.toggleActive(members[1]);
    const req = http.expectOne(`${url}/2`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ active: false });
    req.flush({ ...members[1], active: false });
    expect(fixture.componentInstance.members()[1].active).toBe(false);
  });

  it('retire le membre de la liste', () => {
    const fixture = createPage('CHEF_PROJET');
    fixture.componentInstance.remove(members[1]);
    const req = http.expectOne(`${url}/2`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    expect(fixture.componentInstance.members().map((m) => m.id)).toEqual([1]);
  });

  it('affiche un message clair sur une erreur 403', () => {
    const fixture = createPage('MEMBRE');
    fixture.componentInstance.remove(members[0]);
    http.expectOne(`${url}/1`).flush(null, { status: 403, statusText: 'Forbidden' });
    expect(fixture.componentInstance.actionError()).toContain('Seul le chef de projet');
  });

  it('getMembers appelle GET /members', () => {
    TestBed.inject(MemberApi).getMembers().subscribe();
    expect(http.expectOne(url).request.method).toBe('GET');
  });
});