import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import { readProblem } from '../core/problem';
import { ProfileStatus } from '../readiness/readiness.client';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { MetricCard } from '../shared/metric-card';
import { PageHeader } from '../shared/page-header';
import { StatusBadge, StatusTone } from '../shared/status-badge';
import { ConsentedProfileRecord, PortalClient } from './portal.client';

type FetchState = 'idle' | 'loading' | 'ready' | 'revalidating' | 'error';

const MISSING = 'N/A (Missing)';

@Component({
  selector: 'app-portal-page',
  imports: [Alert, Button, MetricCard, PageHeader, StatusBadge],
  templateUrl: './portal-page.html',
  styleUrl: './portal-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PortalPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly portalApi = inject(PortalClient);

  readonly fetchState = signal<FetchState>('idle');
  readonly profiles = signal<ConsentedProfileRecord[]>([]);
  readonly selected = signal<ConsentedProfileRecord | null>(null);
  readonly consentClosed = signal(false);
  readonly closedDetail = signal('');
  readonly loadError = signal('');
  readonly useLocalTime = signal(false);

  private activeProfileId = '';

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.activeProfileId = params.get('profileId') ?? '';
      this.load();
    });
  }

  load(): void {
    if (this.activeProfileId) {
      this.loadSingle(this.activeProfileId, false);
      return;
    }
    this.loadList();
  }

  viewProfile(profileId: string): void {
    this.loadSingle(profileId, true);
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

  private loadList(): void {
    const hasData = this.profiles().length > 0 || this.selected() !== null;
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.loadError.set('');
    this.closedDetail.set('');

    this.portalApi.list().subscribe({
      next: (rows) => {
        this.profiles.set(rows);
        if (rows.length === 0) {
          this.selected.set(null);
          this.consentClosed.set(true);
          this.closedDetail.set(
            'No live Consent currently grants access to a Financing-readiness profile.',
          );
        } else {
          this.consentClosed.set(false);
          const currentId = this.selected()?.profile.id;
          const next =
            rows.find((row) => row.profile.id === currentId) ?? rows[0];
          this.selected.set(next);
        }
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        this.handleError(error, 'Portal profile list failed.');
      },
    });
  }

  private loadSingle(profileId: string, keepList: boolean): void {
    const hasData = this.selected() !== null || this.profiles().length > 0;
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.loadError.set('');
    this.closedDetail.set('');

    this.portalApi.get(profileId).subscribe({
      next: (record) => {
        this.consentClosed.set(false);
        this.selected.set(record);
        if (!keepList) {
          this.profiles.set([record]);
        }
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        this.handleError(error, 'Profile snapshot read failed.');
      },
    });
  }

  private handleError(error: unknown, fallback: string): void {
    const problem = readProblem(error);
    if (error instanceof HttpErrorResponse && error.status === 403) {
      this.selected.set(null);
      this.profiles.set([]);
      this.consentClosed.set(true);
      this.closedDetail.set(
        problem?.detail ??
          'Consent required. No live Consent grants access to this profile.',
      );
      this.fetchState.set('ready');
      return;
    }
    this.fetchState.set('error');
    this.loadError.set(problem?.detail ?? fallback);
  }
}
