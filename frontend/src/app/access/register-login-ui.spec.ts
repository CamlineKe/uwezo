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

const sessionBody = {
  ownerId: '11111111-1111-1111-1111-111111111111',
  role: 'MSME_OWNER',
  csrfToken: 'csrf-token',
};

describe('RegisterLoginUiTest', () => {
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

  it('starts a session after register', async () => {
    const harness = await RouterTestingHarness.create();
    const loginNav = harness.navigateByUrl('/register');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      { type: 'unauthenticated', title: 'Unauthenticated', status: 401 },
      { status: 401, statusText: 'Unauthorized' },
    );
    await loginNav;
    await harness.fixture.whenStable();

    setInput(harness.routeNativeElement, '#register-email', 'owner@example.test');
    setInput(harness.routeNativeElement, '#register-password', 'password1');
    harness.routeNativeElement?.querySelector('form')?.dispatchEvent(
      new Event('submit'),
    );
    await harness.fixture.whenStable();

    const register = await takeRequest(
      http,
      'https://localhost:8443/api/auth/register',
    );
    expect(register.request.method).toBe('POST');
    expect(register.request.withCredentials).toBe(true);
    register.flush(sessionBody, { status: 201, statusText: 'Created' });
    await harness.fixture.whenStable();

    (await takeRequest(http, 'https://localhost:8443/api/businesses')).flush([]);
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.textContent).toContain('Businesses');
  });

  it('starts a session after log in', async () => {
    const harness = await RouterTestingHarness.create();
    const loginNav = harness.navigateByUrl('/login');
    (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
      { type: 'unauthenticated', title: 'Unauthenticated', status: 401 },
      { status: 401, statusText: 'Unauthorized' },
    );
    await loginNav;
    await harness.fixture.whenStable();

    setInput(harness.routeNativeElement, '#login-email', 'owner@example.test');
    setInput(harness.routeNativeElement, '#login-password', 'password1');
    harness.routeNativeElement?.querySelector('form')?.dispatchEvent(
      new Event('submit'),
    );
    await harness.fixture.whenStable();

    const login = await takeRequest(http, 'https://localhost:8443/api/auth/login');
    expect(login.request.method).toBe('POST');
    expect(login.request.withCredentials).toBe(true);
    login.flush(sessionBody);
    await harness.fixture.whenStable();

    (await takeRequest(http, 'https://localhost:8443/api/businesses')).flush([]);
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.textContent).toContain('Businesses');
  });
});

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
