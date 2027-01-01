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

describe('ReconnectUiTest', () => {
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

  it('reconnects from a Disconnected row without retyping', async () => {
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
    )).flush([
      {
        id: 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
        businessId: '11111111-1111-1111-1111-111111111111',
        providerCode: 'MPESA',
        accountRef: '254700000001',
        status: 'Disconnected',
      },
    ]);
    await harness.fixture.whenStable();

    const reconnect = [...(harness.routeNativeElement?.querySelectorAll('button') ?? [])].find(
      (item) => item.textContent?.trim() === 'Reconnect',
    );
    if (!(reconnect instanceof HTMLButtonElement)) {
      throw new Error('Missing Reconnect button');
    }
    reconnect.click();
    await harness.fixture.whenStable();

    const create = await takeRequest(
      http,
      'https://localhost:8443/api/businesses/11111111-1111-1111-1111-111111111111/connections',
    );
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual({
      providerCode: 'MPESA',
      accountRef: '254700000001',
    });
    create.flush(
      {
        id: 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb',
        businessId: '11111111-1111-1111-1111-111111111111',
        providerCode: 'MPESA',
        accountRef: '254700000001',
        status: 'Connected',
      },
      { status: 201, statusText: 'Created' },
    );
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.textContent).toContain('Connected');
    expect(harness.routeNativeElement?.textContent).not.toContain('Disconnected');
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
