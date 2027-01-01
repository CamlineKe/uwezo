import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { routes } from '../app.routes';
import {
  credentialsInterceptor,
  csrfInterceptor,
  sessionErrorInterceptor,
} from '../core/http.interceptors';
import { SessionRecord } from '../core/session';
import { ReadinessProfileRecord } from './readiness.client';

const BUSINESS_ID = '11111111-1111-1111-1111-111111111111';
const OWNER_SESSION: SessionRecord = {
  ownerId: '22222222-2222-2222-2222-222222222222',
  institutionId: null,
  role: 'MSME_OWNER',
  csrfToken: 'csrf-token',
};

const INCOMPLETE_PROFILE: ReadinessProfileRecord = {
  id: '33333333-3333-3333-3333-333333333333',
  businessId: BUSINESS_ID,
  businessName: 'Kiosk One',
  period: 'month',
  transactionCount: 0,
  status: 'Incomplete',
  cashFlow: {
    period: 'month',
    inflows: '0.00',
    outflows: '0.00',
    net: '0.00',
  },
  indicators: [
    { name: 'Liquidity', value: 'N/A (Missing)' },
    { name: 'Margin', value: 'N/A (Missing)' },
  ],
  generatedAt: '2027-01-01T10:00:00Z',
};

const GENERATED_PROFILE: ReadinessProfileRecord = {
  id: '44444444-4444-4444-4444-444444444444',
  businessId: BUSINESS_ID,
  businessName: 'Kiosk One',
  period: 'week',
  transactionCount: 4,
  status: 'Generated',
  cashFlow: {
    period: 'week',
    inflows: '1200.00',
    outflows: '400.00',
    net: '800.00',
  },
  indicators: [{ name: 'Liquidity', value: '800.00' }],
  generatedAt: '2027-01-01T11:00:00Z',
};

describe('ProfileIncompleteUiTest', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        provideHttpClient(
          withInterceptors([
            credentialsInterceptor,
            csrfInterceptor,
            sessionErrorInterceptor,
          ]),
        ),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
  });

  it('labels a zero-transaction snapshot Incomplete with missing indicators', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl(`/businesses/${BUSINESS_ID}/readiness`);
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      OWNER_SESSION,
    );
    await nav;
    (
      await takeRequest(
        http,
        `https://localhost:8443/api/businesses/${BUSINESS_ID}/profiles`,
      )
    ).flush([]);
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement;
    clickButton(root, 'Generate profile');
    const post = await takeRequest(
      http,
      `https://localhost:8443/api/businesses/${BUSINESS_ID}/profiles`,
    );
    expect(post.request.method).toBe('POST');
    expect(post.request.body).toEqual({ period: 'month' });
    post.flush(INCOMPLETE_PROFILE, { status: 201, statusText: 'Created' });
    await harness.fixture.whenStable();

    expect(root?.textContent).toContain('Incomplete');
    expect(root?.textContent).toContain('zero Transactions');
    expect(root?.textContent).toContain('N/A (Missing)');
    expect(root?.textContent).toContain('KES 0.00');
  });

  it('shows version history and switches viewed snapshot without mutating older rows', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl(`/businesses/${BUSINESS_ID}/readiness`);
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      OWNER_SESSION,
    );
    await nav;
    (
      await takeRequest(
        http,
        `https://localhost:8443/api/businesses/${BUSINESS_ID}/profiles`,
      )
    ).flush([GENERATED_PROFILE, INCOMPLETE_PROFILE]);
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement;
    expect(root?.textContent).toContain('KES 1200.00');
    expect(root?.textContent).toContain('Generated');
    expect(root?.textContent).toContain('Incomplete');

    clickButton(root, 'View');
    await harness.fixture.whenStable();
    expect(root?.textContent).toContain('zero Transactions');
    expect(root?.textContent).toContain('KES 0.00');
  });
});

function clickButton(root: HTMLElement | null, label: string): void {
  const button = [...(root?.querySelectorAll('button') ?? [])].find(
    (item) => item.textContent?.trim() === label,
  );
  if (!(button instanceof HTMLButtonElement)) {
    throw new Error(`Missing button ${label}`);
  }
  button.click();
}

async function takeRequest(http: HttpTestingController, url: string) {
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
