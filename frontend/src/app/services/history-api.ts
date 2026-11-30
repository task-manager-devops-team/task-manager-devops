import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { HistoryEvent } from '../models/history';

@Injectable({ providedIn: 'root' })
export class HistoryApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/history`;

  /** Historique de toutes les tâches, ou d'une seule si taskId est donné (le plus récent d'abord). */
  getHistory(taskId?: number): Observable<HistoryEvent[]> {
    const params = taskId ? new HttpParams().set('taskId', taskId) : undefined;
    return this.http.get<HistoryEvent[]>(this.baseUrl, { params });
  }
}