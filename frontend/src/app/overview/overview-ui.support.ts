import { HttpTestingController } from '@angular/common/http/testing';
import { RouterTestingHarness } from '@angular/router/testing';

import { DashboardRecord } from './overview.client';

export const BUSINESS_ID = '11111111-1111-1111-1111-111111111111';

export function sampleDashboard(
  staleProviders: string[] = [],
): DashboardRecord {
  return {
    cashFlow: {
      period: 'month',
      inflows: '10.00',
      outflows: '4.00',
      net: '6.00',
    },
    health: {
      period: 'month',
      indicators: [
        { name: 'Liquidity', value: '6.00' },
        { name: 'Stability', value: '1.0000' },
        { name: 'Revenue consistency', value: '0.0323' },
        { name: 'Expense sustainability', value: '0.4000' },
        { name: 'Debt burden', value: 'N/A (Missing)' },
      ],
    },
    staleProviders,
  };
}

export async function openOverview(
  http: HttpTestingController,
  dashboard: DashboardRecord,
): Promise<RouterTestingHarness> {
  const harness = await RouterTestingHarness.create();
  const nav = harness.navigateByUrl(`/businesses/${BUSINESS_ID}/overview`);
  (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush({
    ownerId: BUSINESS_ID,
    role: 'MSME_OWNER',
    csrfToken: 'csrf-token',
  });
  await nav;
  (await takeRequest(
    http,
    `https://localhost:8443/api/businesses/${BUSINESS_ID}/dashboard?period=month`,
  )).flush(dashboard);
  await harness.fixture.whenStable();
  return harness;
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
