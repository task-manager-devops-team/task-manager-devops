import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Member, MemberCreate } from '../models/member';

@Injectable({ providedIn: 'root' })
export class MemberApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/members`;

  getMembers(): Observable<Member[]> {
    return this.http.get<Member[]>(this.baseUrl);
  }

  addMember(member: MemberCreate): Observable<Member> {
    return this.http.post<Member>(this.baseUrl, member);
  }

  updateMember(id: number, member: MemberCreate): Observable<Member> {
    return this.http.put<Member>(`${this.baseUrl}/${id}`, member);
  }

  setActive(id: number, active: boolean): Observable<Member> {
    return this.http.patch<Member>(`${this.baseUrl}/${id}`, { active });
  }

  removeMember(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}