import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';

export type OverviewPeriod = 'day' | 'week' | 'month';

export interface CashFlowRecord {
  period: OverviewPeriod;
  inflows: string;
  outflows: string;
  net: string;
}

export interface IndicatorRecord {
  name: string;
  value: string;
}

export interface HealthRecord {
  period: OverviewPeriod;
  indicators: IndicatorRecord[];
}

export interface DashboardRecord {
  cashFlow: CashFlowRecord;
  health: HealthRecord;
  staleProviders: string[];
}

@Injectable({ providedIn: 'root' })
export class OverviewClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  dashboard(businessId: string, period: OverviewPeriod): Observable<DashboardRecord> {
    const params = new HttpParams().set('period', period);
    return this.http
      .get(`${this.apiBase}/api/businesses/${businessId}/dashboard`, { params })
      .pipe(map((payload) => parseDashboard(payload)));
  }
}

export function parseDashboard(payload: unknown): DashboardRecord {
  if (!isRecord(payload)) {
    throw new Error('Dashboard payload is invalid.');
  }
  return {
    cashFlow: parseCashFlow(payload['cashFlow']),
    health: parseHealth(payload['health']),
    staleProviders: parseStaleProviders(payload['staleProviders']),
  };
}

function parseCashFlow(payload: unknown): CashFlowRecord {
  if (!isRecord(payload)) {
    throw new Error('Cash flow payload is invalid.');
  }
  const period = payload['period'];
  const inflows = payload['inflows'];
  const outflows = payload['outflows'];
  const net = payload['net'];
  if (!isPeriod(period) || typeof inflows !== 'string' || typeof outflows !== 'string' || typeof net !== 'string') {
    throw new Error('Cash flow payload is invalid.');
  }
  return { period, inflows, outflows, net };
}

function parseHealth(payload: unknown): HealthRecord {
  if (!isRecord(payload) || !Array.isArray(payload['indicators'])) {
    throw new Error('Health payload is invalid.');
  }
  const period = payload['period'];
  if (!isPeriod(period)) {
    throw new Error('Health payload is invalid.');
  }
  return {
    period,
    indicators: payload['indicators'].map((item) => parseIndicator(item)),
  };
}

function parseIndicator(payload: unknown): IndicatorRecord {
  if (!isRecord(payload)) {
    throw new Error('Indicator payload is invalid.');
  }
  const name = payload['name'];
  const value = payload['value'];
  if (typeof name !== 'string' || typeof value !== 'string') {
    throw new Error('Indicator payload is invalid.');
  }
  return { name, value };
}

function parseStaleProviders(payload: unknown): string[] {
  if (!Array.isArray(payload) || payload.some((item) => typeof item !== 'string')) {
    throw new Error('Stale provider payload is invalid.');
  }
  return payload;
}

function isPeriod(value: unknown): value is OverviewPeriod {
  return value === 'day' || value === 'week' || value === 'month';
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
