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

describe('ConnectBlockedUiTest', () => {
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

  it('keeps entered values when Account is missing', async () => {
    const harness = await openConnections(http);
    clickButton(harness.routeNativeElement, 'Connect');
    await harness.fixture.whenStable();

    setInput(harness.routeNativeElement, '#provider-code', 'MPESA');
    setInput(harness.routeNativeElement, '#account-ref', 'missing-account');
    harness.routeNativeElement?.querySelector('form')?.dispatchEvent(
      new Event('submit'),
    );
    await harness.fixture.whenStable();

    (await takeRequest(
      http,
      'https://localhost:8443/api/businesses/11111111-1111-1111-1111-111111111111/connections',
    )).flush(
      {
        type: 'connect-blocked',
        title: 'Connect blocked',
        status: 422,
        detail: 'Account or Financial provider is missing',
        errors: [{ field: 'accountRef', code: 'missing', message: 'Account is missing.' }],
      },
      { status: 422, statusText: 'Unprocessable Entity' },
    );
    await harness.fixture.whenStable();

    const provider = harness.routeNativeElement?.querySelector('#provider-code');
    const account = harness.routeNativeElement?.querySelector('#account-ref');
    expect(provider instanceof HTMLInputElement && provider.value).toBe('MPESA');
    expect(account instanceof HTMLInputElement && account.value).toBe(
      'missing-account',
    );
    expect(harness.routeNativeElement?.textContent).toContain('Account is missing.');
  });
});

async function openConnections(
  http: HttpTestingController,
): Promise<RouterTestingHarness> {
  const harness = await RouterTestingHarness.create();
  const nav = harness.navigateByUrl(
    '/businesses/11111111-1111-1111-1111-111111111111/connections',
  );
  (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush({
    ownerId: '11111111-1111-1111-1111-111111111111',
    role: 'MSME_OWNER',
    csrfToken: 'csrf-token',
  });
  await nav;
  (await takeRequest(
    http,
    'https://localhost:8443/api/businesses/11111111-1111-1111-1111-111111111111/connections',
  )).flush([]);
  await harness.fixture.whenStable();
  return harness;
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

function setInput(root: HTMLElement | null, selector: string, value: string): void {
  const input = root?.querySelector(selector);
  if (!(input instanceof HTMLInputElement)) {
    throw new Error(`Missing input ${selector}`);
  }
  input.value = value;
  input.dispatchEvent(new Event('input'));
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
