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
import {
  SALES_ID,
  TX_ID,
  clickButton,
  openTransactions,
  sampleTransaction,
  takeRequest,
} from './transactions-ui.support';

describe('SetCategoryUiTest', () => {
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

  it('saves a Category on the Transaction', async () => {
    const harness = await openTransactions(http, [sampleTransaction()]);
    const select = harness.routeNativeElement?.querySelector(`#category-${TX_ID}`);
    if (!(select instanceof HTMLSelectElement)) {
      throw new Error('Missing Category select');
    }
    select.value = SALES_ID;
    select.dispatchEvent(new Event('change'));
    await harness.fixture.whenStable();
    clickButton(harness.routeNativeElement, 'Save Category');
    await harness.fixture.whenStable();

    const patch = await takeRequest(
      http,
      `https://localhost:8443/api/transactions/${TX_ID}/category`,
    );
    expect(patch.request.method).toBe('PATCH');
    expect(patch.request.body).toEqual({ categoryId: SALES_ID });
    patch.flush({
      ...sampleTransaction(),
      categoryId: SALES_ID,
      categoryName: 'Sales',
    });
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.textContent).toContain('Sales');
  });
});
