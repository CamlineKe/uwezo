import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { API_BASE_URL } from '../core/api-base';

export interface CategoryRecord {
  id: string;
  businessId: string;
  name: string;
}

export interface TransactionRecord {
  id: string;
  businessId: string;
  connectionId: string;
  amount: string;
  direction: 'inflow' | 'outflow';
  occurredAt: string;
  callbackReference: string;
  categoryId: string | null;
  categoryName: string | null;
}

@Injectable({ providedIn: 'root' })
export class TransactionsClient {
  private readonly http = inject(HttpClient);
  private readonly apiBase = inject(API_BASE_URL);

  listCategories(businessId: string): Observable<CategoryRecord[]> {
    return this.http
      .get(`${this.apiBase}/api/businesses/${businessId}/categories`)
      .pipe(map((payload) => parseCategoryList(payload)));
  }

  list(businessId: string, limit: number): Observable<TransactionRecord[]> {
    const params = new HttpParams().set('limit', String(limit));
    return this.http
      .get(`${this.apiBase}/api/businesses/${businessId}/transactions`, { params })
      .pipe(map((payload) => parseTransactionList(payload)));
  }

  setCategory(
    transactionId: string,
    categoryId: string | null,
  ): Observable<TransactionRecord> {
    return this.http
      .patch(`${this.apiBase}/api/transactions/${transactionId}/category`, {
        categoryId,
      })
      .pipe(map((payload) => parseTransaction(payload)));
  }
}

export function parseCategoryList(payload: unknown): CategoryRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Category list payload is invalid.');
  }
  return payload.map((item) => parseCategory(item));
}

export function parseCategory(payload: unknown): CategoryRecord {
  if (!isRecord(payload)) {
    throw new Error('Category payload is invalid.');
  }
  const id = payload['id'];
  const businessId = payload['businessId'];
  const name = payload['name'];
  if (typeof id !== 'string' || typeof businessId !== 'string' || typeof name !== 'string') {
    throw new Error('Category payload is invalid.');
  }
  return { id, businessId, name };
}

export function parseTransactionList(payload: unknown): TransactionRecord[] {
  if (!Array.isArray(payload)) {
    throw new Error('Transaction list payload is invalid.');
  }
  return payload.map((item) => parseTransaction(item));
}

export function parseTransaction(payload: unknown): TransactionRecord {
  if (!isRecord(payload)) {
    throw new Error('Transaction payload is invalid.');
  }
  const id = payload['id'];
  const businessId = payload['businessId'];
  const connectionId = payload['connectionId'];
  const amount = payload['amount'];
  const direction = payload['direction'];
  const occurredAt = payload['occurredAt'];
  const callbackReference = payload['callbackReference'];
  const categoryId = payload['categoryId'];
  const categoryName = payload['categoryName'];
  if (
    typeof id !== 'string' ||
    typeof businessId !== 'string' ||
    typeof connectionId !== 'string' ||
    typeof amount !== 'string' ||
    (direction !== 'inflow' && direction !== 'outflow') ||
    typeof occurredAt !== 'string' ||
    typeof callbackReference !== 'string' ||
    !(categoryId === null || typeof categoryId === 'string') ||
    !(categoryName === null || typeof categoryName === 'string' || categoryName === undefined)
  ) {
    throw new Error('Transaction payload is invalid.');
  }
  return {
    id,
    businessId,
    connectionId,
    amount,
    direction,
    occurredAt,
    callbackReference,
    categoryId: categoryId ?? null,
    categoryName: typeof categoryName === 'string' ? categoryName : null,
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
