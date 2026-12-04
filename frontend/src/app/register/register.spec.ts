import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Register } from './register';

const URL = 'http://localhost:8080/api/auth/register';

describe('Register', () => {
  let http: HttpTestingController;
  let router: Router;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Register],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
  });

  function create(): ComponentFixture<Register> {
    const fixture = TestBed.createComponent(Register);
    fixture.detectChanges();
    return fixture;
  }

  function fill(fixture: ComponentFixture<Register>, password = 'Test1234!', confirm = password) {
    fixture.componentInstance.form.setValue({
      name: 'Sara',
      email: 'sara@test.com',
      password,
      confirm,
    });
  }

  function page(fixture: ComponentFixture<Register>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  it('does not call the API and shows the errors when the form is empty', () => {
    const fixture = create();

    fixture.componentInstance.submit();
    fixture.detectChanges();

    http.expectNone(URL);
    expect(fixture.componentInstance.form.controls.name.touched).toBe(true);
    expect(page(fixture).textContent).toContain('Le nom est obligatoire');
  });

  it('refuses two different passwords', () => {
    const fixture = create();
    fill(fixture, 'Test1234!', 'Autre1234!');

    fixture.componentInstance.submit();
    fixture.detectChanges();

    http.expectNone(URL);
    expect(page(fixture).querySelector('.field-error')?.textContent).toContain(
      'Les mots de passe ne correspondent pas',
    );
  });

  it('toggles the visibility of both password fields', () => {
    const fixture = create();
    const inputs = page(fixture).querySelectorAll<HTMLInputElement>(
      'input[autocomplete="new-password"]',
    );
    expect([...inputs].map((i) => i.type)).toEqual(['password', 'password']);

    fixture.componentInstance.togglePassword();
    fixture.detectChanges();

    expect([...inputs].map((i) => i.type)).toEqual(['text', 'text']);
  });

  it('creates the account, then redirects to the login page', () => {
    vi.useFakeTimers();
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const fixture = create();
    fill(fixture);

    fixture.componentInstance.submit();
    fixture.detectChanges();
    const request = http.expectOne(URL);
    expect(request.request.body).toEqual({
      name: 'Sara',
      email: 'sara@test.com',
      password: 'Test1234!',
    });
    expect(page(fixture).querySelector<HTMLButtonElement>('button[type="submit"]')?.disabled).toBe(
      true,
    );

    request.flush(null);
    fixture.detectChanges();
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toContain(
      'Votre compte a bien été créé',
    );
    expect(navigate).not.toHaveBeenCalled();

    vi.advanceTimersByTime(2500);
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  const errors: [number, string][] = [
    [409, 'Un compte existe déjà avec cet email.'],
    [500, 'Une erreur est survenue. Réessayez plus tard.'],
  ];
  for (const [status, message] of errors) {
    it(`shows a clear message for HTTP ${status}`, () => {
      const fixture = create();
      fill(fixture);

      fixture.componentInstance.submit();
      http.expectOne(URL).flush({}, { status, statusText: 'Erreur' });
      fixture.detectChanges();

      expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain(message);
      expect(fixture.componentInstance.loading()).toBe(false);
    });
  }

  it('says the server is unreachable when the network fails', () => {
    const fixture = create();
    fill(fixture);

    fixture.componentInstance.submit();
    http.expectOne(URL).error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(fixture.componentInstance.errorMessage()).toBe(
      'Serveur injoignable. Réessayez dans un instant.',
    );
  });
});
