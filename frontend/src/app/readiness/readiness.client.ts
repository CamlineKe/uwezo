import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';
import {
  CashFlowRecord,
  IndicatorRecord,
  OverviewPeriod,
} from '../overview/overview.client';

export type ProfileStatus = 'Incomplete' | 'Generated';

export interface ReadinessProfileRecord {
  id: string;
  businessId: string;
  businessName: string;
  period: OverviewPeriod;
  transactionCount: number;
  status: ProfileStatus;
  cashFlow: CashFlowRecord;
  indicators: IndicatorRecord[];
  generatedAt: string;
}

@Injectable({ providedIn: 'root' })
export class ReadinessClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  list(businessId: string): Observable<ReadinessProfileRecord[]> {
    return this.http
      .get(`${this.apiBase}/api/businesses/${businessId}/profiles`)
      .pipe(map((payload) => parseProfileList(payload)));
  }

  get(profileId: string): Observable<ReadinessProfileRecord> {
    return this.http
      .get(`${this.apiBase}/api/profiles/${profileId}`)
      .pipe(map((payload) => parseReadinessProfile(payload)));
  }

  generate(
    businessId: string,
    period: OverviewPeriod,
  ): Observable<ReadinessProfileRecord> {
    return this.http
      .post(`${this.apiBase}/api/businesses/${businessId}/profiles`, { period })
      .pipe(map((payload) => parseReadinessProfile(payload)));
  }
}

export function parseProfileList(payload: unknown): ReadinessProfileRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Profile list payload is invalid.');
  }
  return payload.map((item) => parseReadinessProfile(item));
}

export function parseReadinessProfile(payload: unknown): ReadinessProfileRecord {
  if (!isRecord(payload)) {
    throw new Error('Readiness profile payload is invalid.');
  }
  const id = payload['id'];
  const businessId = payload['businessId'];
  const businessName = payload['businessName'];
  const period = payload['period'];
  const transactionCount = payload['transactionCount'];
  const status = payload['status'];
  const generatedAt = payload['generatedAt'];

  if (
    typeof id !== 'string' ||
    typeof businessId !== 'string' ||
    typeof businessName !== 'string' ||
    !isPeriod(period) ||
    typeof transactionCount !== 'number' ||
    !Number.isInteger(transactionCount) ||
    transactionCount < 0 ||
    !isProfileStatus(status) ||
    typeof generatedAt !== 'string'
  ) {
    throw new Error('Readiness profile payload is invalid.');
  }

  return {
    id,
    businessId,
    businessName,
    period,
    transactionCount,
    status,
    cashFlow: parseCashFlow(payload['cashFlow']),
    indicators: parseIndicators(payload['indicators']),
    generatedAt,
  };
}

function parseCashFlow(payload: unknown): CashFlowRecord {
  if (!isRecord(payload)) {
    throw new Error('Profile cash flow payload is invalid.');
  }
  const period = payload['period'];
  const inflows = payload['inflows'];
  const outflows = payload['outflows'];
  const net = payload['net'];
  if (
    !isPeriod(period) ||
    typeof inflows !== 'string' ||
    typeof outflows !== 'string' ||
    typeof net !== 'string'
  ) {
    throw new Error('Profile cash flow payload is invalid.');
  }
  return { period, inflows, outflows, net };
}

function parseIndicators(payload: unknown): IndicatorRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Profile indicators payload is invalid.');
  }
  return payload.map((item) => {
    if (
      !isRecord(item) ||
      typeof item['name'] !== 'string' ||
      typeof item['value'] !== 'string'
    ) {
      throw new Error('Profile indicator payload is invalid.');
    }
    return { name: item['name'], value: item['value'] };
  });
}

function isPeriod(value: unknown): value is OverviewPeriod {
  return value === 'day' || value === 'week' || value === 'month';
}

function isProfileStatus(value: unknown): value is ProfileStatus {
  return value === 'Incomplete' || value === 'Generated';
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
