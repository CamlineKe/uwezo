import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { routes } from '../app.routes';
import {
  credentialsInterceptor,
  csrfInterceptor,
  sessionErrorInterceptor,
} from '../core/http.interceptors';
import { openOverview, sampleDashboard } from './overview-ui.support';

describe('CashActivityOmittedUiTest', () => {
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

  it('shows Cash flow and Indicators and omits Cash activity', async () => {
    const harness = await openOverview(http, sampleDashboard());
    const text = harness.routeNativeElement?.textContent ?? '';
    expect(text).toContain('Net Cash flow');
    expect(text).toContain('Liquidity');
    expect(text).not.toContain('Cash activity');
  });
});
