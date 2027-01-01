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

describe('AuthFieldErrorUiTest', () => {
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

  it('keeps entered values when register fields are missing', async () => {
    const harness = await openRegister(http);
    setInput(harness.routeNativeElement, '#register-email', 'owner@example.test');
    harness.routeNativeElement?.querySelector('form')?.dispatchEvent(
      new Event('submit'),
    );
    await harness.fixture.whenStable();

    const email = harness.routeNativeElement?.querySelector('#register-email');
    expect(email instanceof HTMLInputElement && email.value).toBe(
      'owner@example.test',
    );
    expect(harness.routeNativeElement?.textContent).toContain('Enter a password.');
  });

  it('keeps entered values when the API returns field errors', async () => {
    const harness = await openLogin(http);
    setInput(harness.routeNativeElement, '#login-email', 'owner@example.test');
    setInput(harness.routeNativeElement, '#login-password', 'password1');
    harness.routeNativeElement?.querySelector('form')?.dispatchEvent(
      new Event('submit'),
    );
    await harness.fixture.whenStable();

    (await takeRequest(http, 'https://localhost:8443/api/auth/login')).flush(
      {
        type: 'validation',
        title: 'Validation failed',
        status: 400,
        detail: 'Request fields are invalid',
        errors: [{ field: 'email', code: 'invalid', message: 'Email is invalid.' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await harness.fixture.whenStable();

    const email = harness.routeNativeElement?.querySelector('#login-email');
    const password = harness.routeNativeElement?.querySelector('#login-password');
    expect(email instanceof HTMLInputElement && email.value).toBe(
      'owner@example.test',
    );
    expect(password instanceof HTMLInputElement && password.value).toBe(
      'password1',
    );
    expect(harness.routeNativeElement?.textContent).toContain('Email is invalid.');
  });
});

async function openRegister(
  http: HttpTestingController,
): Promise<RouterTestingHarness> {
  const harness = await RouterTestingHarness.create();
  const nav = harness.navigateByUrl('/register');
  (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
    { type: 'unauthenticated', title: 'Unauthenticated', status: 401 },
    { status: 401, statusText: 'Unauthorized' },
  );
  await nav;
  await harness.fixture.whenStable();
  return harness;
}

async function openLogin(
  http: HttpTestingController,
): Promise<RouterTestingHarness> {
  const harness = await RouterTestingHarness.create();
  const nav = harness.navigateByUrl('/login');
  (await takeRequest(http, 'https://localhost:8443/api/auth/session')).flush(
    { type: 'unauthenticated', title: 'Unauthenticated', status: 401 },
    { status: 401, statusText: 'Unauthorized' },
  );
  await nav;
  await harness.fixture.whenStable();
  return harness;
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
