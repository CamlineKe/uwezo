import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';

export interface BusinessRecord {
  id: string;
  name: string;
}

@Injectable({ providedIn: 'root' })
export class BusinessClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  list(): Observable<BusinessRecord[]> {
    return this.http
      .get(`${this.apiBase}/api/businesses`)
      .pipe(map((payload) => parseBusinessList(payload)));
  }

  create(name: string): Observable<BusinessRecord> {
    return this.http
      .post(`${this.apiBase}/api/businesses`, { name })
      .pipe(map((payload) => parseBusiness(payload)));
  }
}

export function parseBusinessList(payload: unknown): BusinessRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Business list payload is invalid.');
  }
  return payload.map((item) => parseBusiness(item));
}

export function parseBusiness(payload: unknown): BusinessRecord {
  if (!isRecord(payload)) {
    throw new Error('Business payload is invalid.');
  }
  const id = payload['id'];
  const name = payload['name'];
  if (typeof id !== 'string' || typeof name !== 'string') {
    throw new Error('Business payload is invalid.');
  }
  return { id, name };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
