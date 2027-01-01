import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';

export interface ConnectionRecord {
  id: string;
  businessId: string;
  providerCode: string;
  accountRef: string;
  status: 'Connected' | 'Stale' | 'Disconnected';
}

@Injectable({ providedIn: 'root' })
export class ConnectClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  list(businessId: string): Observable<ConnectionRecord[]> {
    return this.http
      .get(`${this.apiBase}/api/businesses/${businessId}/connections`)
      .pipe(map((payload) => parseConnectionList(payload)));
  }

  connect(
    businessId: string,
    providerCode: string,
    accountRef: string,
  ): Observable<ConnectionRecord> {
    return this.http
      .post(`${this.apiBase}/api/businesses/${businessId}/connections`, {
        providerCode,
        accountRef,
      })
      .pipe(map((payload) => parseConnection(payload)));
  }

  disconnect(connectionId: string): Observable<ConnectionRecord> {
    return this.http
      .post(`${this.apiBase}/api/connections/${connectionId}/disconnect`, {})
      .pipe(map((payload) => parseConnection(payload)));
  }
}

export function parseConnectionList(payload: unknown): ConnectionRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Connection list payload is invalid.');
  }
  return payload.map((item) => parseConnection(item));
}

export function parseConnection(payload: unknown): ConnectionRecord {
  if (!isRecord(payload)) {
    throw new Error('Connection payload is invalid.');
  }
  const id = payload['id'];
  const businessId = payload['businessId'];
  const providerCode = payload['providerCode'];
  const accountRef = payload['accountRef'];
  const status = payload['status'];
  if (
    typeof id !== 'string' ||
    typeof businessId !== 'string' ||
    typeof providerCode !== 'string' ||
    typeof accountRef !== 'string' ||
    (status !== 'Connected' && status !== 'Stale' && status !== 'Disconnected')
  ) {
    throw new Error('Connection payload is invalid.');
  }
  return { id, businessId, providerCode, accountRef, status };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
