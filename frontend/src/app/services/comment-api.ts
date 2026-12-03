import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { TaskComment } from '../models/comment';

/** US15 : commentaires d'une tâche (/api/tasks/:id/comments). */
@Injectable({ providedIn: 'root' })
export class CommentApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/tasks`;

  /** Du plus ancien au plus récent. */
  list(taskId: number): Observable<TaskComment[]> {
    return this.http.get<TaskComment[]>(`${this.baseUrl}/${taskId}/comments`);
  }

  add(taskId: number, content: string): Observable<TaskComment> {
    return this.http.post<TaskComment>(`${this.baseUrl}/${taskId}/comments`, { content });
  }

  remove(taskId: number, commentId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${taskId}/comments/${commentId}`);
  }
}
