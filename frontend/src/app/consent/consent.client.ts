import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';

export type ConsentStatus = 'Live' | 'Expired' | 'Revoked';
export type ConsentDurationDays = 7 | 30 | 90;

export interface FinancialInstitutionRecord {
  id: string;
  code: string;
  name: string;
}

export interface ConsentRecord {
  id: string;
  businessId: string;
  profileId: string;
  institutionId: string;
  institutionName: string;
  purpose: string;
  status: ConsentStatus;
  grantedAt: string;
  expiresAt: string;
  revokedAt: string | null;
}

export interface ConsentGrantPayload {
  institutionId: string;
  purpose: string;
  durationDays?: ConsentDurationDays | null;
  expiresAt?: string | null;
}

@Injectable({ providedIn: 'root' })
export class ConsentClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  listInstitutions(): Observable<FinancialInstitutionRecord[]> {
    return this.http
      .get(`${this.apiBase}/api/institutions`)
      .pipe(map((payload) => parseInstitutionList(payload)));
  }

  list(businessId: string): Observable<ConsentRecord[]> {
    return this.http
      .get(`${this.apiBase}/api/businesses/${businessId}/consents`)
      .pipe(map((payload) => parseConsentList(payload)));
  }

  grant(
    profileId: string,
    body: ConsentGrantPayload,
  ): Observable<ConsentRecord> {
    return this.http
      .post(`${this.apiBase}/api/profiles/${profileId}/consents`, body)
      .pipe(map((payload) => parseConsent(payload)));
  }

  revoke(consentId: string): Observable<ConsentRecord> {
    return this.http
      .post(`${this.apiBase}/api/consents/${consentId}/revoke`, {})
      .pipe(map((payload) => parseConsent(payload)));
  }
}

export function parseInstitutionList(
  payload: unknown,
): FinancialInstitutionRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Institution list payload is invalid.');
  }
  return payload.map((item) => {
    if (
      !isRecord(item) ||
      typeof item['id'] !== 'string' ||
      typeof item['code'] !== 'string' ||
      typeof item['name'] !== 'string'
    ) {
      throw new Error('Institution payload is invalid.');
    }
    return {
      id: item['id'],
      code: item['code'],
      name: item['name'],
    };
  });
}

export function parseConsentList(payload: unknown): ConsentRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Consent list payload is invalid.');
  }
  return payload.map((item) => parseConsent(item));
}

export function parseConsent(payload: unknown): ConsentRecord {
  if (!isRecord(payload)) {
    throw new Error('Consent payload is invalid.');
  }
  const id = payload['id'];
  const businessId = payload['businessId'];
  const profileId = payload['profileId'];
  const institutionId = payload['institutionId'];
  const institutionName = payload['institutionName'];
  const purpose = payload['purpose'];
  const status = payload['status'];
  const grantedAt = payload['grantedAt'];
  const expiresAt = payload['expiresAt'];
  const rawRevokedAt = payload['revokedAt'];

  if (
    typeof id !== 'string' ||
    typeof businessId !== 'string' ||
    typeof profileId !== 'string' ||
    typeof institutionId !== 'string' ||
    typeof institutionName !== 'string' ||
    typeof purpose !== 'string' ||
    !isConsentStatus(status) ||
    typeof grantedAt !== 'string' ||
    typeof expiresAt !== 'string' ||
    (rawRevokedAt !== null &&
      rawRevokedAt !== undefined &&
      typeof rawRevokedAt !== 'string')
  ) {
    throw new Error('Consent payload is invalid.');
  }

  return {
    id,
    businessId,
    profileId,
    institutionId,
    institutionName,
    purpose,
    status,
    grantedAt,
    expiresAt,
    revokedAt: typeof rawRevokedAt === 'string' ? rawRevokedAt : null,
  };
}

function isConsentStatus(value: unknown): value is ConsentStatus {
  return value === 'Live' || value === 'Expired' || value === 'Revoked';
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
