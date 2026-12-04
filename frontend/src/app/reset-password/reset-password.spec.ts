import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { ResetPassword } from './reset-password';

const URL = 'http://localhost:8080/api/auth/reset-password';

describe('ResetPassword', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'reset-password', component: ResetPassword }]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  /** Ouvre la page comme depuis le lien reçu par email. */
  async function open(url: string) {
    const harness = await RouterTestingHarness.create();
    const component = await harness.navigateByUrl(url, ResetPassword);
    harness.detectChanges();
    return { harness, component, page: harness.routeNativeElement as HTMLElement };
  }

  it('explains that the link is invalid when the token is missing', async () => {
    const { component, page } = await open('/reset-password');

    component.submit();

    http.expectNone(URL);
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('le jeton est manquant');
    expect(page.querySelector('form')).toBeNull();
  });

  it('refuses two different passwords', async () => {
    const { harness, component, page } = await open('/reset-password?token=abc');
    component.form.setValue({ password: 'Test1234!', confirm: 'Autre1234!' });

    component.submit();
    harness.detectChanges();

    http.expectNone(URL);
    expect(page.querySelector('.field-error')?.textContent).toContain('ne correspondent pas');
  });

  it('toggles the visibility of the password fields', async () => {
    const { harness, component, page } = await open('/reset-password?token=abc');
    const input = page.querySelector<HTMLInputElement>('input[formControlName="password"]')!;
    expect(input.type).toBe('password');

    component.togglePassword();
    harness.detectChanges();

    expect(input.type).toBe('text');
  });

  it('sends the token with the new password, then confirms', async () => {
    const { harness, component, page } = await open('/reset-password?token=abc');
    component.form.setValue({ password: 'Nouveau123!', confirm: 'Nouveau123!' });

    component.submit();
    const request = http.expectOne(URL);
    expect(request.request.body).toEqual({ token: 'abc', password: 'Nouveau123!' });
    request.flush(null);
    harness.detectChanges();

    expect(page.querySelector('[role="status"]')?.textContent).toContain('bien été modifié');
    expect(page.querySelector('a[href="/login"]')).not.toBeNull();
  });

  it('explains that the link has expired', async () => {
    const { harness, component, page } = await open('/reset-password?token=vieux');
    component.form.setValue({ password: 'Nouveau123!', confirm: 'Nouveau123!' });

    component.submit();
    http.expectOne(URL).flush({}, { status: 400, statusText: 'Bad Request' });
    harness.detectChanges();

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Lien invalide ou expiré');
    expect(component.loading()).toBe(false);
  });

  it('says the server is unreachable when the network fails', async () => {
    const { component } = await open('/reset-password?token=abc');
    component.form.setValue({ password: 'Nouveau123!', confirm: 'Nouveau123!' });

    component.submit();
    http.expectOne(URL).error(new ProgressEvent('error'));

    expect(component.errorMessage()).toBe('Serveur injoignable. Réessayez dans un instant.');
  });
});
