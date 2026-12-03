import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { environment } from '../../environments/environment';
import { CommentApi } from './comment-api';
import { ReminderApi } from './reminder-api';

describe('US15 / US16 : services commentaires et rappels', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list appelle GET /tasks/:id/comments', () => {
    TestBed.inject(CommentApi).list(3).subscribe();
    const req = http.expectOne(`${environment.apiUrl}/tasks/3/comments`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('add envoie le contenu en POST', () => {
    TestBed.inject(CommentApi).add(3, 'Je m’en occupe').subscribe();
    const req = http.expectOne(`${environment.apiUrl}/tasks/3/comments`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ content: 'Je m’en occupe' });
    req.flush({});
  });

  it('remove appelle DELETE /tasks/:id/comments/:commentId', () => {
    TestBed.inject(CommentApi).remove(3, 8).subscribe();
    const req = http.expectOne(`${environment.apiUrl}/tasks/3/comments/8`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });

  it('getMine appelle GET /reminders', () => {
    TestBed.inject(ReminderApi).getMine().subscribe();
    const req = http.expectOne(`${environment.apiUrl}/reminders`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });
});
