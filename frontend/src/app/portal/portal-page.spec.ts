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
import { ConsentedProfileRecord } from './portal.client';

const PROFILE_ID = '33333333-3333-3333-3333-333333333333';
const INSTITUTION_SESSION: SessionRecord = {
  ownerId: null,
  institutionId: '55555555-5555-5555-5555-555555555555',
  role: 'FINANCIAL_INSTITUTION',
  csrfToken: 'csrf-token',
};

const CONSENTED: ConsentedProfileRecord = {
  consentId: '66666666-6666-6666-6666-666666666666',
  purpose: 'Working capital review',
  expiresAt: '2027-01-31T10:00:00Z',
  profile: {
    id: PROFILE_ID,
    businessId: '11111111-1111-1111-1111-111111111111',
    businessName: 'Kiosk One',
    period: 'month',
    transactionCount: 5,
    status: 'Generated',
    cashFlow: {
      period: 'month',
      inflows: '1000.00',
      outflows: '400.00',
      net: '600.00',
    },
    indicators: [{ name: 'Liquidity', value: '600.00' }],
    generatedAt: '2027-01-01T10:00:00Z',
  },
};

describe('PortalProfileUiTest and ConsentClosedUiTest', () => {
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

  it('shows consented immutable snapshot without raw Transactions', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl('/portal/profile');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      INSTITUTION_SESSION,
    );
    await nav;
    (
      await takeRequest(http, 'https://localhost:8443/api/portal/profiles')
    ).flush([CONSENTED]);
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement;
    expect(root?.textContent).toContain('Kiosk One');
    expect(root?.textContent).toContain('Working capital review');
    expect(root?.textContent).toContain('KES 1000.00');
    expect(root?.textContent).toContain('Raw Transactions are not shared.');
  });

  it('shows Consent required when portal has no live Consent', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl('/portal/profile');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      INSTITUTION_SESSION,
    );
    await nav;
    (
      await takeRequest(http, 'https://localhost:8443/api/portal/profiles')
    ).flush([]);
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement;
    expect(root?.textContent).toContain('Consent required');
    expect(root?.textContent).toContain('share stays closed');
  });

  it('keeps share closed on 403 consent-required for direct profile lookup', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl(`/portal/profile?profileId=${PROFILE_ID}`);
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      INSTITUTION_SESSION,
    );
    await nav;
    (
      await takeRequest(
        http,
        `https://localhost:8443/api/portal/profiles/${PROFILE_ID}`,
      )
    ).flush(
      {
        type: 'consent-required',
        title: 'Consent required',
        status: 403,
        detail: 'No live Consent grants access to this profile.',
      },
      { status: 403, statusText: 'Forbidden' },
    );
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement;
    expect(root?.textContent).toContain('Consent required');
    expect(root?.textContent).not.toContain('KES 1000.00');
  });
});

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
