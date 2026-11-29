import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../environments/environment';
import { Login } from './login';

describe('US9 : compte désactivé', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  it('affiche un message dédié quand le serveur répond 403', () => {
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ email: 'wiam@test.com', password: 'Test1234!' });

    fixture.componentInstance.submit();
    http.expectOne(`${environment.apiUrl}/auth/login`).flush({}, { status: 403, statusText: 'Forbidden' });

    expect(fixture.componentInstance.errorMessage()).toContain('désactivé');
    http.verify();
  });
});