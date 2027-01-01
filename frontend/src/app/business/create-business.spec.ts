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

describe('CreateBusiness path on /businesses', () => {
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

  it('creates a Business for a signed-in owner', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl('/businesses');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush({
      ownerId: '11111111-1111-1111-1111-111111111111',
      role: 'MSME_OWNER',
      csrfToken: 'csrf-token',
    });
    await nav;
    (await takeRequest(http, 'https://localhost:8443/api/businesses')).flush([]);
    await harness.fixture.whenStable();

    const input = harness.routeNativeElement?.querySelector('#business-name');
    if (!(input instanceof HTMLInputElement)) {
      throw new Error('Missing Business name field');
    }
    input.value = 'Kiosk One';
    input.dispatchEvent(new Event('input'));
    harness.routeNativeElement?.querySelector('form')?.dispatchEvent(
      new Event('submit'),
    );
    await harness.fixture.whenStable();

    const create = await takeRequest(http, 'https://localhost:8443/api/businesses');
    expect(create.request.method).toBe('POST');
    expect(create.request.headers.get('X-CSRF-TOKEN')).toBe('csrf-token');
    expect(create.request.withCredentials).toBe(true);
    create.flush(
      { id: '22222222-2222-2222-2222-222222222222', name: 'Kiosk One' },
      { status: 201, statusText: 'Created' },
    );
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.textContent).toContain('Kiosk One');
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
