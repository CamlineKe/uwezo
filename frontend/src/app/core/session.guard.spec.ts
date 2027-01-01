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
} from './http.interceptors';

describe('session guard', () => {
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

  it('sends a signed-out visitor from /businesses to /login', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl('/businesses');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      { type: 'unauthenticated', title: 'Unauthenticated', status: 401 },
      { status: 401, statusText: 'Unauthorized' },
    );
    await nav;
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.textContent).toContain('Log in');
  });

  it('sends an unknown path to /businesses', async () => {
    const harness = await RouterTestingHarness.create();
    const nav = harness.navigateByUrl('/missing');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush({
      ownerId: '11111111-1111-1111-1111-111111111111',
      role: 'MSME_OWNER',
      csrfToken: 'csrf-token',
    });
    await nav;
    (await takeRequest(http, 'https://localhost:8443/api/businesses')).flush([]);
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.textContent).toContain('Businesses');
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
