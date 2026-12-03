import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Reminder } from '../models/reminder';

/** US16 : mes rappels d'échéance (même règle que le mail : responsable, sinon créateur). */
@Injectable({ providedIn: 'root' })
export class ReminderApi {
  private readonly http = inject(HttpClient);

  getMine(): Observable<Reminder[]> {
    return this.http.get<Reminder[]>(`${environment.apiUrl}/reminders`);
  }
}
