import {
  HttpTestingController,
} from '@angular/common/http/testing';
import { RouterTestingHarness } from '@angular/router/testing';

import { TransactionRecord } from './transactions.client';

export const BUSINESS_ID = '11111111-1111-1111-1111-111111111111';
export const TX_ID = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa';
export const SALES_ID = 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb';
export const OTHER_ID = 'cccccccc-cccc-cccc-cccc-cccccccccccc';

export function sampleTransaction(): TransactionRecord {
  return {
    id: TX_ID,
    businessId: BUSINESS_ID,
    connectionId: 'dddddddd-dddd-dddd-dddd-dddddddddddd',
    amount: '12.00',
    direction: 'inflow',
    occurredAt: '2027-01-01T08:00:00Z',
    callbackReference: 'list-1',
    categoryId: null,
    categoryName: null,
  };
}

export async function openTransactions(
  http: HttpTestingController,
  rows: TransactionRecord[],
): Promise<RouterTestingHarness> {
  const harness = await RouterTestingHarness.create();
  const nav = harness.navigateByUrl(`/businesses/${BUSINESS_ID}/transactions`);
  (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush({
    ownerId: BUSINESS_ID,
    role: 'MSME_OWNER',
    csrfToken: 'csrf-token',
  });
  await nav;
  (await takeRequest(
    http,
    `https://localhost:8443/api/businesses/${BUSINESS_ID}/categories`,
  )).flush([
    { id: SALES_ID, businessId: BUSINESS_ID, name: 'Sales' },
    { id: OTHER_ID, businessId: BUSINESS_ID, name: 'Other' },
  ]);
  (await takeRequest(
    http,
    `https://localhost:8443/api/businesses/${BUSINESS_ID}/transactions?limit=50`,
  )).flush(rows);
  await harness.fixture.whenStable();
  return harness;
}

export function clickButton(root: HTMLElement | null, label: string): void {
  const button = [...(root?.querySelectorAll('button') ?? [])].find(
    (item) => item.textContent?.trim() === label,
  );
  if (!(button instanceof HTMLButtonElement)) {
    throw new Error(`Missing button ${label}`);
  }
  button.click();
}

export async function takeRequest(http: HttpTestingController, url: string) {
  for (let attempt = 0; attempt < 20; attempt++) {
    const matches = http.match(url);
    if (matches.length === 1) {
      return matches[0];
    }
    if (matches.length > 1) {
      throw new Error(`Expected one request for ${url}, found ${matches.length}`);
    }
    await new Promise((resolve) => setTimeout(resolve, 0));
  }
  throw new Error(`Timed out waiting for ${url}`);
}
