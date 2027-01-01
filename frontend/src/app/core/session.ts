import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { API_BASE_URL } from './api-base';

export type SessionState =
  | 'bootstrapping'
  | 'authenticated'
  | 'reauth-challenge'
  | 'signed-out';

export type SessionRole = 'MSME_OWNER' | 'FINANCIAL_INSTITUTION';

export interface SessionRecord {
  ownerId: string | null;
  institutionId: string | null;
  role: SessionRole;
  csrfToken: string;
}

@Injectable({ providedIn: 'root' })
export class SessionStore {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);
  private readonly stateSignal = signal<SessionState>('bootstrapping');
  private readonly sessionSignal = signal<SessionRecord | null>(null);
  private inflight: Promise<void> | null = null;

  readonly state = this.stateSignal.asReadonly();
  readonly session = this.sessionSignal.asReadonly();
  readonly authenticated = computed(() => this.stateSignal() === 'authenticated');
  readonly role = computed<SessionRole | null>(
    () => this.sessionSignal()?.role ?? null,
  );
  readonly isOwner = computed(() => this.role() === 'MSME_OWNER');
  readonly isInstitution = computed(
    () => this.role() === 'FINANCIAL_INSTITUTION',
  );
  readonly csrfToken = computed(() => this.sessionSignal()?.csrfToken ?? '');

  bootstrap(): Promise<void> {
    if (this.inflight) {
      return this.inflight;
    }
    this.stateSignal.set('bootstrapping');
    this.inflight = this.readSession()
      .then((session) => {
        this.sessionSignal.set(session);
        this.stateSignal.set('authenticated');
      })
      .catch(() => {
        this.sessionSignal.set(null);
        this.stateSignal.set('signed-out');
      })
      .finally(() => {
        this.inflight = null;
      });
    return this.inflight;
  }

  accept(session: SessionRecord): void {
    this.sessionSignal.set(session);
    this.stateSignal.set('authenticated');
  }

  markSignedOut(): void {
    this.sessionSignal.set(null);
    this.stateSignal.set('signed-out');
  }

  markReauth(): void {
    this.stateSignal.set('reauth-challenge');
  }

  private async readSession(): Promise<SessionRecord> {
    const payload: unknown = await firstValueFrom(
      this.http.get(`${this.apiBase}/api/auth/session`),
    );
    return parseSession(payload);
  }
}

export function parseSession(payload: unknown): SessionRecord {
  if (!isRecord(payload)) {
    throw new Error('Session payload is invalid.');
  }
  const role = payload['role'];
  const csrfToken = payload['csrfToken'];
  const ownerId = readNullableId(payload['ownerId']);
  const institutionId = readNullableId(payload['institutionId']);

  if (
    !isRole(role) ||
    typeof csrfToken !== 'string' ||
    csrfToken.length === 0 ||
    ownerId === undefined ||
    institutionId === undefined
  ) {
    throw new Error('Session payload is invalid.');
  }
  if (role === 'MSME_OWNER' && !ownerId) {
    throw new Error('Session payload is invalid.');
  }
  if (role === 'FINANCIAL_INSTITUTION' && !institutionId) {
    throw new Error('Session payload is invalid.');
  }
  return { ownerId, institutionId, role, csrfToken };
}

function readNullableId(value: unknown): string | null | undefined {
  if (value === null || value === undefined) {
    return null;
  }
  if (typeof value === 'string' && value.length > 0) {
    return value;
  }
  return undefined;
}

function isRole(value: unknown): value is SessionRole {
  return value === 'MSME_OWNER' || value === 'FINANCIAL_INSTITUTION';
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
