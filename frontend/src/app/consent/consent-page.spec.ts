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
import { ReadinessProfileRecord } from '../readiness/readiness.client';
import { ConsentRecord, FinancialInstitutionRecord } from './consent.client';

const BUSINESS_ID = '11111111-1111-1111-1111-111111111111';
const PROFILE_ID = '33333333-3333-3333-3333-333333333333';
const INSTITUTION_ID = '55555555-5555-5555-5555-555555555555';
const CONSENT_ID = '66666666-6666-6666-6666-666666666666';

const OWNER_SESSION: SessionRecord = {
  ownerId: '22222222-2222-2222-2222-222222222222',
  institutionId: null,
  role: 'MSME_OWNER',
  csrfToken: 'csrf-token',
};

const PROFILE: ReadinessProfileRecord = {
  id: PROFILE_ID,
  businessId: BUSINESS_ID,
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
};

const INSTITUTION: FinancialInstitutionRecord = {
  id: INSTITUTION_ID,
  code: 'SANDBOX_BANK',
  name: 'Sandbox Bank',
};

const LIVE_CONSENT: ConsentRecord = {
  id: CONSENT_ID,
  businessId: BUSINESS_ID,
  profileId: PROFILE_ID,
  institutionId: INSTITUTION_ID,
  institutionName: 'Sandbox Bank',
  purpose: 'Working capital review',
  status: 'Live',
  grantedAt: '2027-01-01T10:00:00Z',
  expiresAt: '2027-01-31T10:00:00Z',
  revokedAt: null,
};

describe('ConsentDoubleSubmitUiTest', () => {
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

  it('disables Grant Consent while in flight and handles 409 inline while keeping values', async () => {
    const harness = await openConsent(http, []);
    const root = harness.routeNativeElement;

    setInputValue(root, '#consent-purpose', 'Working capital review');
    await harness.fixture.whenStable();

    const submitButton = findButton(root, 'Grant Consent');
    submitButton.click();
    await harness.fixture.whenStable();

    expect(submitButton.disabled).toBe(true);
    expect(submitButton.textContent?.trim()).toBe('Saving...');

    // Second click while request is in flight must not dispatch another POST.
    submitButton.click();
    const post = await takeRequest(
      http,
      `https://localhost:8443/api/profiles/${PROFILE_ID}/consents`,
    );
    expect(post.request.method).toBe('POST');
    expect(post.request.body).toEqual({
      institutionId: INSTITUTION_ID,
      purpose: 'Working capital review',
      durationDays: 30,
      expiresAt: null,
    });

    post.flush(
      {
        type: 'consent-conflict',
        title: 'Consent conflict',
        status: 409,
        detail: 'A live Consent already exists for this profile and institution.',
      },
      { status: 409, statusText: 'Conflict' },
    );
    await harness.fixture.whenStable();

    expect(root?.querySelector('[role="alert"]')?.textContent).toContain(
      'live Consent already exists',
    );
    const purposeInput = root?.querySelector('#consent-purpose') as HTMLInputElement;
    expect(purposeInput.value).toBe('Working capital review');
    expect(findButton(root, 'Grant Consent').disabled).toBe(false);
  });

  it('confirms Consent revoke in a modal and marks the row Revoked', async () => {
    const harness = await openConsent(http, [LIVE_CONSENT]);
    const root = harness.routeNativeElement;

    findButton(root, 'Revoke').click();
    await harness.fixture.whenStable();

    const dialog = root?.querySelector('[role="dialog"]');
    expect(dialog?.getAttribute('aria-modal')).toBe('true');
    expect(dialog?.getAttribute('aria-labelledby')).toBe('revoke-consent-title');
    expect(dialog?.textContent).toContain('Sandbox Bank');

    findButton(root, 'Revoke Consent').click();
    const post = await takeRequest(
      http,
      `https://localhost:8443/api/consents/${CONSENT_ID}/revoke`,
    );
    expect(post.request.method).toBe('POST');
    post.flush({
      ...LIVE_CONSENT,
      status: 'Revoked',
      revokedAt: '2027-01-01T12:00:00Z',
    });
    await harness.fixture.whenStable();

    expect(root?.querySelector('[role="dialog"]')).toBeNull();
    expect(root?.textContent).toContain('Revoked');
    expect(root?.textContent).toContain('Consent revoked for Sandbox Bank.');
  });
});

async function openConsent(
  http: HttpTestingController,
  consents: ConsentRecord[],
) {
  const harness = await RouterTestingHarness.create();
  const nav = harness.navigateByUrl(`/businesses/${BUSINESS_ID}/consent`);
  (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
    OWNER_SESSION,
  );
  await nav;
  (
    await takeRequest(
      http,
      `https://localhost:8443/api/businesses/${BUSINESS_ID}/profiles`,
    )
  ).flush([PROFILE]);
  (await takeRequest(http, 'https://localhost:8443/api/institutions')).flush([
    INSTITUTION,
  ]);
  (
    await takeRequest(
      http,
      `https://localhost:8443/api/businesses/${BUSINESS_ID}/consents`,
    )
  ).flush(consents);
  await harness.fixture.whenStable();
  return harness;
}

function setInputValue(
  root: HTMLElement | null,
  selector: string,
  value: string,
): void {
  const input = root?.querySelector(selector);
  if (!(input instanceof HTMLInputElement)) {
    throw new Error(`Missing input ${selector}`);
  }
  input.value = value;
  input.dispatchEvent(new Event('input'));
}

function findButton(root: HTMLElement | null, label: string): HTMLButtonElement {
  const button = [...(root?.querySelectorAll('button') ?? [])].find(
    (item) => item.textContent?.trim() === label,
  );
  if (!(button instanceof HTMLButtonElement)) {
    throw new Error(`Missing button ${label}`);
  }
  return button;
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
