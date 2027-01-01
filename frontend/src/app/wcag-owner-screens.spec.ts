import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { App } from './app';
import { routes } from './app.routes';
import {
  credentialsInterceptor,
  csrfInterceptor,
  sessionErrorInterceptor,
} from './core/http.interceptors';
import { SessionRecord, SessionStore } from './core/session';
import { openOverview, sampleDashboard } from './overview/overview-ui.support';
import { openTransactions, sampleTransaction } from './transactions/transactions-ui.support';

const BUSINESS_ID = '11111111-1111-1111-1111-111111111111';
const SESSION: SessionRecord = {
  ownerId: BUSINESS_ID,
  role: 'MSME_OWNER',
  csrfToken: 'csrf-token',
};

describe('WcagOwnerScreensTest', () => {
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

  it('gives login labeled fields and one heading', async () => {
    const login = await openGuest('/login');
    assertHeading(login, 'Log in');
    assertLabeledInput(login, 'login-email', 'Email');
    assertLabeledInput(login, 'login-password', 'Password');
  });

  it('gives register labeled fields and one heading', async () => {
    const register = await openGuest('/register');
    assertHeading(register, 'Register');
    assertLabeledInput(register, 'register-email', 'Email');
    assertLabeledInput(register, 'register-password', 'Password');
  });

  it('gives Businesses a heading, labeled create field, and table headers', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl('/businesses');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(SESSION);
    await nav;
    (await takeRequest(http, 'https://localhost:8443/api/businesses')).flush([
      { id: BUSINESS_ID, name: 'Kiosk One' },
    ]);
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement;
    assertHeading(root, 'Businesses');
    assertLabeledInput(root, 'business-name', 'Business name');
    assertTableHeaders(root, ['Business', 'Overview', 'Connections', 'Transactions']);
  });

  it('gives Connections a heading, named Connect control, and table headers', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl(`/businesses/${BUSINESS_ID}/connections`);
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(SESSION);
    await nav;
    (await takeRequest(
      http,
      `https://localhost:8443/api/businesses/${BUSINESS_ID}/connections`,
    )).flush([
      {
        id: 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
        businessId: BUSINESS_ID,
        providerCode: 'MPESA',
        accountRef: '254700000001',
        status: 'Connected',
      },
    ]);
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement;
    assertHeading(root, 'Connections');
    assertNamedButton(root, 'Connect');
    assertTableHeaders(root, ['Financial provider', 'Account', 'Status', 'Action']);

    clickButton(root, 'Connect');
    await harness.fixture.whenStable();
    const dialog = root?.querySelector('[role="dialog"]');
    expect(dialog?.getAttribute('aria-modal')).toBe('true');
    expect(dialog?.getAttribute('aria-labelledby')).toBe('connect-title');
    assertLabeledInput(root, 'provider-code', 'Financial provider');
    assertLabeledInput(root, 'account-ref', 'Account');
  });

  it('gives Transactions a heading, caption, and labeled Category control', async () => {
    const harness = await openTransactions(http, [sampleTransaction()]);
    const root = harness.routeNativeElement;
    assertHeading(root, 'Transactions');
    expect(root?.querySelector('caption')?.textContent).toContain(
      'Recorded Transactions',
    );
    assertTableHeaders(root, [
      'Recorded at',
      'Callback ref',
      'Amount',
      'Category',
      'Details',
    ]);
    const select = root?.querySelector('select');
    const label = root?.querySelector('label[for="' + select?.id + '"]');
    expect(label?.textContent).toContain('Category for list-1');
    expect(root?.querySelector('[role="group"]')?.getAttribute('aria-label')).toBe(
      'Transaction filter',
    );
  });

  it('gives Overview a heading, named regions, and a period table caption', async () => {
    const harness = await openOverview(http, sampleDashboard());
    const root = harness.routeNativeElement;
    assertHeading(root, 'Overview');
    expect(root?.querySelector('[role="group"]')?.getAttribute('aria-label')).toBe(
      'Period',
    );
    expect(root?.querySelector('[aria-label="Cash flow"]')).toBeTruthy();
    expect(root?.querySelector('[aria-label="Indicators"]')).toBeTruthy();
    expect(root?.querySelector('caption')?.textContent).toContain('Period Cash flow');
    assertTableHeaders(root, ['Period', 'Inflows', 'Outflows', 'Net']);
    expect(root?.textContent).toContain('KES 10.00');
    expect(root?.textContent).toContain('Liquidity');

    const kpiHeadings = [
      ...(root?.querySelectorAll('[aria-label="Cash flow"] h2') ?? []),
    ].map((heading) => heading.textContent?.trim());
    expect(kpiHeadings).toEqual(['Inflows', 'Outflows', 'Net Cash flow']);

    const kpiValues = [
      ...(root?.querySelectorAll('.metric-value') ?? []),
    ].map((value) => value.textContent?.trim());
    expect(kpiValues).toEqual(['KES 10.00', 'KES 4.00', 'KES 6.00']);

    const periodButtons = [
      ...(root?.querySelectorAll('[aria-label="Period"] app-button') ?? []),
    ];
    expect(periodButtons.map((button) => button.getAttribute('aria-pressed'))).toEqual([
      'false',
      'false',
      'true',
    ]);
  });

  it('renders the sidebar landmark, collapsed mark, and <= 5 mobile nav items', async () => {
    const session = TestBed.inject(SessionStore);
    const router = TestBed.inject(Router);
    session.accept(SESSION);
    await router.navigateByUrl(`/businesses/${BUSINESS_ID}/overview`);

    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    (await takeRequest(
      http,
      `https://localhost:8443/api/businesses/${BUSINESS_ID}/dashboard?period=month`,
    )).flush(sampleDashboard());
    fixture.detectChanges();
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    const sidebarNav = root.querySelector('aside.sidebar nav[aria-label="Owner"]');
    expect(sidebarNav).toBeTruthy();
    const desktopLinks = [...(sidebarNav?.querySelectorAll('a') ?? [])].map((link) =>
      link.textContent?.trim(),
    );
    expect(desktopLinks).toEqual([
      'Businesses',
      'Overview',
      'Transactions',
      'Connections',
    ]);

    const mobileLinks = root.querySelectorAll('nav.mobile-nav a');
    expect(mobileLinks.length).toBeGreaterThan(0);
    expect(mobileLinks.length).toBeLessThanOrEqual(5);

    const toggle = root.querySelector('.collapse-toggle');
    expect(toggle?.getAttribute('aria-expanded')).toBe('true');
    if (!(toggle instanceof HTMLButtonElement)) {
      throw new Error('Missing sidebar collapse toggle');
    }
    toggle.click();
    fixture.detectChanges();
    expect(toggle.getAttribute('aria-expanded')).toBe('false');
    expect(root.querySelector('.wordmark-mark')?.textContent?.trim()).toBe('U');
    expect(root.querySelector('.app-shell')?.classList.contains('is-collapsed')).toBe(
      true,
    );
  });
});

async function openGuest(path: string): Promise<HTMLElement | null> {
  const http = TestBed.inject(HttpTestingController);
  const harness = await RouterTestingHarness.create();
  const nav = harness.navigateByUrl(path);
  (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
    { type: 'unauthenticated', title: 'Unauthenticated', status: 401 },
    { status: 401, statusText: 'Unauthorized' },
  );
  await nav;
  await harness.fixture.whenStable();
  return harness.routeNativeElement;
}

function assertHeading(root: HTMLElement | null, text: string): void {
  const headings = [...(root?.querySelectorAll('h1') ?? [])];
  expect(headings.length).toBe(1);
  expect(headings[0]?.textContent).toContain(text);
}

function assertLabeledInput(
  root: HTMLElement | null,
  inputId: string,
  label: string,
): void {
  const input = root?.querySelector('#' + inputId);
  const fieldLabel = root?.querySelector('label[for="' + inputId + '"]');
  expect(input).toBeTruthy();
  expect(fieldLabel?.textContent).toContain(label);
}

function assertTableHeaders(root: HTMLElement | null, headers: string[]): void {
  const cells = [...(root?.querySelectorAll('th') ?? [])].map(
    (cell) => cell.textContent?.trim() ?? '',
  );
  for (const header of headers) {
    expect(cells).toContain(header);
  }
}

function assertNamedButton(root: HTMLElement | null, label: string): void {
  const button = [...(root?.querySelectorAll('button') ?? [])].find(
    (item) => item.textContent?.trim() === label,
  );
  expect(button).toBeTruthy();
}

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
