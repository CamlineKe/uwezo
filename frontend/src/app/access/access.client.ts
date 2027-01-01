import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';
import { SessionRecord, parseSession } from '../core/session';

@Injectable({ providedIn: 'root' })
export class AccessClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  register(email: string, password: string): Observable<SessionRecord> {
    return this.http
      .post(`${this.apiBase}/api/auth/register`, { email, password })
      .pipe(map((payload) => parseSession(payload)));
  }

  login(email: string, password: string): Observable<SessionRecord> {
    return this.http
      .post(`${this.apiBase}/api/auth/login`, { email, password })
      .pipe(map((payload) => parseSession(payload)));
  }

  logout(): Observable<void> {
    return this.http.post(`${this.apiBase}/api/auth/logout`, {}).pipe(
      map(() => undefined),
    );
  }
}
