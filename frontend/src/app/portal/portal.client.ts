import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';
import {
  ReadinessProfileRecord,
  parseReadinessProfile,
} from '../readiness/readiness.client';

export interface ConsentedProfileRecord {
  consentId: string;
  purpose: string;
  expiresAt: string;
  profile: ReadinessProfileRecord;
}

@Injectable({ providedIn: 'root' })
export class PortalClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  list(): Observable<ConsentedProfileRecord[]> {
    return this.http
      .get(`${this.apiBase}/api/portal/profiles`)
      .pipe(map((payload) => parseConsentedProfileList(payload)));
  }

  get(profileId: string): Observable<ConsentedProfileRecord> {
    return this.http
      .get(`${this.apiBase}/api/portal/profiles/${profileId}`)
      .pipe(map((payload) => parseConsentedProfile(payload)));
  }
}

export function parseConsentedProfileList(
  payload: unknown,
): ConsentedProfileRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Consented profile list payload is invalid.');
  }
  return payload.map((item) => parseConsentedProfile(item));
}

export function parseConsentedProfile(
  payload: unknown,
): ConsentedProfileRecord {
  if (!isRecord(payload)) {
    throw new Error('Consented profile payload is invalid.');
  }
  const consentId = payload['consentId'];
  const purpose = payload['purpose'];
  const expiresAt = payload['expiresAt'];

  if (
    typeof consentId !== 'string' ||
    typeof purpose !== 'string' ||
    typeof expiresAt !== 'string'
  ) {
    throw new Error('Consented profile payload is invalid.');
  }

  return {
    consentId,
    purpose,
    expiresAt,
    profile: parseReadinessProfile(payload['profile']),
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
