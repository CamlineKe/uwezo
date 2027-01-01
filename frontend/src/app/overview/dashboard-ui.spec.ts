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

describe('DashboardUiTest', () => {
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

  it('shows period Cash flow and named Indicators', async () => {
    const harness = await openOverview(http, sampleDashboard());
    const text = harness.routeNativeElement?.textContent ?? '';
    expect(text).toContain('KES 10.00');
    expect(text).toContain('KES 4.00');
    expect(text).toContain('KES 6.00');
    expect(text).toContain('Liquidity');
    expect(text).toContain('Stability');
    expect(text).toContain('Revenue consistency');
    expect(text).toContain('Expense sustainability');
    expect(text).toContain('Debt burden');
    expect(text).toContain('N/A (Missing)');
  });
});
