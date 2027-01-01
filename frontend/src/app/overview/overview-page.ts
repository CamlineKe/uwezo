import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';

import { readProblem } from '../core/problem';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { MetricCard } from '../shared/metric-card';
import { PageHeader } from '../shared/page-header';
import {
  DashboardRecord,
  OverviewClient,
  OverviewPeriod,
} from './overview.client';

type FetchState = 'idle' | 'loading' | 'ready' | 'revalidating' | 'error';

const MISSING = 'N/A (Missing)';

@Component({
  selector: 'app-overview-page',
  imports: [Alert, Button, MetricCard, PageHeader],
  templateUrl: './overview-page.html',
  styleUrl: './overview-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class OverviewPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly overviewApi = inject(OverviewClient);

  readonly businessId = this.route.snapshot.paramMap.get('businessId') ?? '';
  readonly fetchState = signal<FetchState>('idle');
  readonly period = signal<OverviewPeriod>('month');
  readonly dashboard = signal<DashboardRecord | null>(null);
  readonly loadError = signal('');

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.period.set(readPeriod(params.get('period')));
      this.load();
    });
  }

  load(): void {
    const hasData = this.dashboard() !== null;
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.loadError.set('');
    this.overviewApi.dashboard(this.businessId, this.period()).subscribe({
      next: (record) => {
        this.dashboard.set(record);
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.fetchState.set('error');
        this.loadError.set(problem?.detail ?? 'Overview read failed.');
      },
    });
  }

  setPeriod(period: OverviewPeriod): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { period },
      queryParamsHandling: 'merge',
    });
  }

  moneyLabel(value: string): string {
    if (value === MISSING) {
      return MISSING;
    }
    return `KES ${value}`;
  }

  indicatorLabel(name: string, value: string): string {
    if (value === MISSING) {
      return MISSING;
    }
    if (name === 'Liquidity') {
      return this.moneyLabel(value);
    }
    return value;
  }
}

function readPeriod(value: string | null): OverviewPeriod {
  if (value === 'day' || value === 'week' || value === 'month') {
    return value;
  }
  return 'month';
}
