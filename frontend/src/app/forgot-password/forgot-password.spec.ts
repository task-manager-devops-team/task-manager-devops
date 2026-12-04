import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ForgotPassword } from './forgot-password';

const URL = 'http://localhost:8080/api/auth/forgot-password';

describe('ForgotPassword', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ForgotPassword],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function create(email = ''): ComponentFixture<ForgotPassword> {
    const fixture = TestBed.createComponent(ForgotPassword);
    fixture.componentInstance.form.setValue({ email });
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<ForgotPassword>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  it('does not call the API when the email is missing', () => {
    const fixture = create();

    fixture.componentInstance.submit();
    fixture.detectChanges();

    http.expectNone(URL);
    expect(page(fixture).textContent).toContain("L'email est obligatoire");
  });

  it('does not call the API when the email is malformed', () => {
    const fixture = create('pas-un-email');

    fixture.componentInstance.submit();
    fixture.detectChanges();

    http.expectNone(URL);
    expect(page(fixture).textContent).toContain("Format d'email invalide");
  });

  it('sends the email and confirms', () => {
    const fixture = create('sara@test.com');

    fixture.componentInstance.submit();
    fixture.detectChanges();
    const request = http.expectOne(URL);
    expect(request.request.body).toEqual({ email: 'sara@test.com' });
    expect(page(fixture).querySelector<HTMLButtonElement>('button[type="submit"]')?.disabled).toBe(
      true,
    );

    request.flush(null);
    fixture.detectChanges();

    expect(page(fixture).querySelector('[role="status"]')?.textContent).toContain('un email vient');
    expect(page(fixture).querySelector('form')).toBeNull();
  });

  it('shows the same message for an unknown account (no account enumeration)', () => {
    const fixture = create('inconnu@test.com');

    fixture.componentInstance.submit();
    http.expectOne(URL).flush({}, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(fixture.componentInstance.sent()).toBe(true);
    expect(page(fixture).querySelector('[role="alert"]')).toBeNull();
  });

  it('asks to retry when the server fails', () => {
    const fixture = create('sara@test.com');

    fixture.componentInstance.submit();
    http.expectOne(URL).flush({}, { status: 503, statusText: 'Unavailable' });
    fixture.detectChanges();

    expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain(
      'Service indisponible',
    );
    expect(page(fixture).querySelector('form')).not.toBeNull();
  });

  it('asks to retry when the network fails', () => {
    const fixture = create('sara@test.com');

    fixture.componentInstance.submit();
    http.expectOne(URL).error(new ProgressEvent('error'));

    expect(fixture.componentInstance.errorMessage()).toContain('Service indisponible');
    expect(fixture.componentInstance.sent()).toBe(false);
  });
});
