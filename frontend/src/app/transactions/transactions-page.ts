import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { readProblem } from '../core/problem';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { Drawer } from '../shared/drawer';
import { PageHeader } from '../shared/page-header';
import { StatusBadge } from '../shared/status-badge';
import {
  CategoryRecord,
  TransactionRecord,
  TransactionsClient,
} from './transactions.client';

type FetchState = 'idle' | 'loading' | 'ready' | 'revalidating' | 'error';
type TxFilter = 'all' | 'uncategorized' | 'categorized';

@Component({
  selector: 'app-transactions-page',
  imports: [FormsModule, RouterLink, Alert, Button, Drawer, PageHeader, StatusBadge],
  templateUrl: './transactions-page.html',
  styleUrl: './transactions-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TransactionsPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly transactionsApi = inject(TransactionsClient);

  readonly businessId = this.route.snapshot.paramMap.get('businessId') ?? '';
  readonly fetchState = signal<FetchState>('idle');
  readonly transactions = signal<TransactionRecord[]>([]);
  readonly categories = signal<CategoryRecord[]>([]);
  readonly listError = signal('');
  readonly saveError = signal('');
  readonly savingId = signal('');
  readonly drafts = signal<Record<string, string>>({});
  readonly filter = signal<TxFilter>('all');
  readonly limit = signal(50);
  readonly drawerId = signal('');

  readonly visibleRows = computed(() => {
    const filter = this.filter();
    return this.transactions().filter((row) => {
      if (filter === 'uncategorized') {
        return row.categoryId === null;
      }
      if (filter === 'categorized') {
        return row.categoryId !== null;
      }
      return true;
    });
  });

  readonly drawerRow = computed(() =>
    this.transactions().find((row) => row.id === this.drawerId()) ?? null,
  );

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.filter.set(readFilter(params.get('filter')));
      this.limit.set(readLimit(params.get('limit')));
      this.drawerId.set(params.get('drawer') ?? '');
      this.load();
    });
  }

  load(): void {
    const hasData = this.transactions().length > 0 || this.fetchState() === 'ready';
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.listError.set('');
    this.transactionsApi.listCategories(this.businessId).subscribe({
      next: (rows) => {
        this.categories.set(rows);
        this.loadTransactions();
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.fetchState.set('error');
        this.listError.set(problem?.detail ?? 'Category list failed.');
      },
    });
  }

  setFilter(filter: TxFilter): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { filter, drawer: this.drawerId() || null, limit: this.limit() },
      queryParamsHandling: 'merge',
    });
  }

  resetFilters(): void {
    this.setFilter('all');
  }

  openDrawer(transactionId: string): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        filter: this.filter(),
        drawer: transactionId,
        limit: this.limit(),
      },
      queryParamsHandling: 'merge',
    });
  }

  closeDrawer(): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { filter: this.filter(), drawer: null, limit: this.limit() },
      queryParamsHandling: 'merge',
    });
  }

  draftFor(row: TransactionRecord): string {
    return this.drafts()[row.id] ?? row.categoryId ?? '';
  }

  setDraft(transactionId: string, categoryId: string): void {
    this.drafts.update((current) => ({ ...current, [transactionId]: categoryId }));
  }

  saveCategory(row: TransactionRecord): void {
    if (this.savingId()) {
      return;
    }
    const select = document.getElementById(`category-${row.id}`);
    const draft =
      select instanceof HTMLSelectElement ? select.value : this.draftFor(row);
    this.savingId.set(row.id);
    this.saveError.set('');
    this.transactionsApi.setCategory(row.id, draft === '' ? null : draft).subscribe({
      next: (updated) => {
        this.transactions.update((rows) =>
          rows.map((item) => (item.id === updated.id ? updated : item)),
        );
        this.drafts.update((current) => {
          const next = { ...current };
          delete next[row.id];
          return next;
        });
        this.savingId.set('');
        if (this.filter() !== 'all') {
          this.setFilter('all');
        }
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.savingId.set('');
        this.saveError.set(problem?.detail ?? 'Category save failed.');
      },
    });
  }

  amountLabel(row: TransactionRecord): string {
    const sign = row.direction === 'outflow' ? '-' : '+';
    return `${sign}KES ${row.amount}`;
  }

  private loadTransactions(): void {
    this.transactionsApi.list(this.businessId, this.limit()).subscribe({
      next: (rows) => {
        this.transactions.set(rows);
        this.fetchState.set('ready');
        if (this.drawerId() && !rows.some((row) => row.id === this.drawerId())) {
          this.drawerId.set('');
        }
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.fetchState.set('error');
        this.listError.set(problem?.detail ?? 'Transaction list failed.');
      },
    });
  }
}

function readFilter(value: string | null): TxFilter {
  if (value === 'uncategorized' || value === 'categorized') {
    return value;
  }
  return 'all';
}

function readLimit(value: string | null): number {
  const parsed = Number(value);
  if (!Number.isInteger(parsed) || parsed < 1 || parsed > 100) {
    return 50;
  }
  return parsed;
}
