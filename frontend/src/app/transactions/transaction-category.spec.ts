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
  OTHER_ID,
  SALES_ID,
  TX_ID,
  clickButton,
  openTransactions,
  sampleTransaction,
  takeRequest,
} from './transactions-ui.support';

describe('TransactionCategoryTest', () => {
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

  it('sets, changes, and clears Category', async () => {
    const harness = await openTransactions(http, [sampleTransaction()]);
    await saveCategory(harness, http, SALES_ID, 'Sales');
    await saveCategory(harness, http, OTHER_ID, 'Other');
    await saveCategory(harness, http, '', null);
    expect(harness.routeNativeElement?.textContent).toContain('Uncategorized');
    expect(harness.routeNativeElement?.textContent).toContain('list-1');
  });
});

async function saveCategory(
  harness: Awaited<ReturnType<typeof openTransactions>>,
  http: HttpTestingController,
  categoryId: string,
  categoryName: string | null,
): Promise<void> {
  const select = harness.routeNativeElement?.querySelector(`#category-${TX_ID}`);
  if (!(select instanceof HTMLSelectElement)) {
    throw new Error('Missing Category select');
  }
  select.value = categoryId;
  select.dispatchEvent(new Event('change'));
  await harness.fixture.whenStable();
  clickButton(harness.routeNativeElement, 'Save Category');
  await harness.fixture.whenStable();
  const patch = await takeRequest(
    http,
    `https://localhost:8443/api/transactions/${TX_ID}/category`,
  );
  expect(patch.request.body).toEqual({
    categoryId: categoryId === '' ? null : categoryId,
  });
  patch.flush({
    ...sampleTransaction(),
    categoryId: categoryId === '' ? null : categoryId,
    categoryName,
  });
  await harness.fixture.whenStable();
}
