import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { readProblem } from '../core/problem';
import { OverviewPeriod } from '../overview/overview.client';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { MetricCard } from '../shared/metric-card';
import { PageHeader } from '../shared/page-header';
import { StatusBadge, StatusTone } from '../shared/status-badge';
import {
  ProfileStatus,
  ReadinessClient,
  ReadinessProfileRecord,
} from './readiness.client';

type FetchState = 'idle' | 'loading' | 'ready' | 'revalidating' | 'error';

const MISSING = 'N/A (Missing)';

@Component({
  selector: 'app-readiness-page',
  imports: [
    ReactiveFormsModule,
    Alert,
    Button,
    MetricCard,
    PageHeader,
    StatusBadge,
  ],
  templateUrl: './readiness-page.html',
  styleUrl: './readiness-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReadinessPage implements OnInit {
  private readonly forms = inject(NonNullableFormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly readinessApi = inject(ReadinessClient);

  readonly businessId = this.route.snapshot.paramMap.get('businessId') ?? '';
  readonly form = this.forms.group({
    period: this.forms.control<OverviewPeriod>('month'),
  });
  readonly fetchState = signal<FetchState>('idle');
  readonly profiles = signal<ReadinessProfileRecord[]>([]);
  readonly selectedId = signal('');
  readonly submitting = signal(false);
  readonly useLocalTime = signal(false);
  readonly loadError = signal('');
  readonly actionError = signal('');
  readonly actionNotice = signal('');

  readonly selectedProfile = computed<ReadinessProfileRecord | null>(() => {
    const list = this.profiles();
    if (list.length === 0) {
      return null;
    }
    const id = this.selectedId();
    return list.find((item) => item.id === id) ?? list[0] ?? null;
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    const hasData = this.profiles().length > 0 || this.fetchState() === 'ready';
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.loadError.set('');
    this.readinessApi.list(this.businessId).subscribe({
      next: (rows) => {
        this.profiles.set(rows);
        if (rows.length > 0 && !rows.some((row) => row.id === this.selectedId())) {
          this.selectedId.set(rows[0].id);
        }
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.fetchState.set('error');
        this.loadError.set(problem?.detail ?? 'Readiness profile read failed.');
      },
    });
  }

  generate(): void {
    if (this.submitting()) {
      return;
    }
    this.submitting.set(true);
    this.actionError.set('');
    this.actionNotice.set('');
    const { period } = this.form.getRawValue();
    this.readinessApi.generate(this.businessId, period).subscribe({
      next: (created) => {
        this.profiles.update((rows) => [
          created,
          ...rows.filter((row) => row.id !== created.id),
        ]);
        this.selectedId.set(created.id);
        this.fetchState.set('ready');
        this.submitting.set(false);
        this.actionNotice.set(
          created.status === 'Incomplete'
            ? 'Snapshot created with status Incomplete.'
            : 'Snapshot generated.',
        );
      },
      error: (error: unknown) => {
        this.submitting.set(false);
        const problem = readProblem(error);
        this.actionError.set(
          problem?.detail ?? 'Could not generate a readiness profile.',
        );
      },
    });
  }

  selectProfile(profileId: string): void {
    this.selectedId.set(profileId);
    this.actionError.set('');
  }

  toggleTimeZone(): void {
    this.useLocalTime.update((value) => !value);
  }

  statusTone(status: ProfileStatus): StatusTone {
    return status === 'Generated' ? 'success' : 'warning';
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

  formatTimestamp(iso: string): string {
    const parsed = new Date(iso);
    if (Number.isNaN(parsed.getTime())) {
      return iso;
    }
    if (this.useLocalTime()) {
      return parsed.toLocaleString();
    }
    return `${parsed.toISOString().replace('T', ' ').slice(0, 19)} UTC`;
  }
}
