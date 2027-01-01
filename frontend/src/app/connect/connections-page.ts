import {
  ChangeDetectionStrategy,
  Component,
  HostListener,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { DirtyForm } from '../core/session.guard';
import { fieldMessage, readProblem } from '../core/problem';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { Field } from '../shared/field';
import { Modal } from '../shared/modal';
import { PageHeader } from '../shared/page-header';
import { StatusBadge, StatusTone } from '../shared/status-badge';
import { ConnectClient, ConnectionRecord } from './connect.client';

type FetchState = 'idle' | 'loading' | 'ready' | 'revalidating' | 'error';

@Component({
  selector: 'app-connections-page',
  imports: [ReactiveFormsModule, Alert, Button, Field, Modal, PageHeader, StatusBadge],
  templateUrl: './connections-page.html',
  styleUrl: './connections-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConnectionsPage implements OnInit, DirtyForm {
  private readonly forms = inject(NonNullableFormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly connectApi = inject(ConnectClient);

  readonly businessId = this.route.snapshot.paramMap.get('businessId') ?? '';
  readonly form = this.forms.group({
    providerCode: ['', Validators.required],
    accountRef: ['', Validators.required],
  });
  readonly fetchState = signal<FetchState>('idle');
  readonly connections = signal<ConnectionRecord[]>([]);
  readonly modalOpen = signal(false);
  readonly submitting = signal(false);
  readonly reconnectingId = signal('');
  readonly formError = signal('');
  readonly providerError = signal('');
  readonly accountError = signal('');
  readonly listError = signal('');

  ngOnInit(): void {
    this.load();
  }

  isDirty(): boolean {
    return this.modalOpen() && this.form.dirty && !this.submitting();
  }

  @HostListener('window:beforeunload', ['$event'])
  onBeforeUnload(event: BeforeUnloadEvent): void {
    if (this.isDirty()) {
      event.preventDefault();
    }
  }

  load(): void {
    const hasData = this.connections().length > 0 || this.fetchState() === 'ready';
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.listError.set('');
    this.connectApi.list(this.businessId).subscribe({
      next: (rows) => {
        this.connections.set(visibleConnections(rows));
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.fetchState.set('error');
        this.listError.set(problem?.detail ?? 'Connection list failed.');
      },
    });
  }

  openConnect(): void {
    this.form.reset({ providerCode: '', accountRef: '' });
    this.formError.set('');
    this.providerError.set('');
    this.accountError.set('');
    this.modalOpen.set(true);
  }

  closeConnect(): void {
    if (this.submitting()) {
      return;
    }
    this.modalOpen.set(false);
  }

  submit(): void {
    this.form.markAllAsTouched();
    this.providerError.set(
      this.form.controls.providerCode.invalid ? 'Enter a Financial provider.' : '',
    );
    this.accountError.set(
      this.form.controls.accountRef.invalid ? 'Enter an Account.' : '',
    );
    this.formError.set('');
    if (this.form.invalid || this.submitting()) {
      this.focusFirstInvalid();
      return;
    }
    const { providerCode, accountRef } = this.form.getRawValue();
    this.connect(providerCode, accountRef, true);
  }

  reconnect(connection: ConnectionRecord): void {
    if (this.submitting() || this.reconnectingId()) {
      return;
    }
    this.reconnectingId.set(connection.id);
    this.connect(connection.providerCode, connection.accountRef, false);
  }

  disconnect(connection: ConnectionRecord): void {
    this.connectApi.disconnect(connection.id).subscribe({
      next: (updated) => {
        this.connections.update((rows) =>
          visibleConnections(rows.map((row) => (row.id === updated.id ? updated : row))),
        );
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.listError.set(problem?.detail ?? 'Disconnect failed.');
      },
    });
  }

  statusTone(status: string): StatusTone {
    const normalized = status.toLowerCase();
    if (normalized === 'connected') {
      return 'success';
    }
    if (normalized === 'stale') {
      return 'warning';
    }
    if (normalized === 'disconnected') {
      return 'neutral';
    }
    return 'danger';
  }

  private connect(
    providerCode: string,
    accountRef: string,
    fromModal: boolean,
  ): void {
    this.submitting.set(true);
    this.connectApi.connect(this.businessId, providerCode, accountRef).subscribe({
      next: (created) => {
        this.connections.update((rows) => visibleConnections([...rows, created]));
        this.form.reset({ providerCode: '', accountRef: '' });
        this.submitting.set(false);
        this.reconnectingId.set('');
        this.fetchState.set('ready');
        if (fromModal) {
          this.modalOpen.set(false);
        }
      },
      error: (error: unknown) => {
        this.submitting.set(false);
        this.reconnectingId.set('');
        const problem = readProblem(error);
        if (!fromModal) {
          this.listError.set(problem?.detail ?? 'Reconnect failed.');
          return;
        }
        this.providerError.set(fieldMessage(problem, 'providerCode'));
        this.accountError.set(fieldMessage(problem, 'accountRef'));
        if (!this.providerError() && !this.accountError()) {
          this.formError.set(problem?.detail ?? 'Connect failed.');
        }
        this.focusFirstInvalid();
      },
    });
  }

  private focusFirstInvalid(): void {
    const id = this.providerError()
      ? 'provider-code'
      : this.accountError()
        ? 'account-ref'
        : '';
    if (!id) {
      return;
    }
    document.getElementById(id)?.focus();
  }
}

function visibleConnections(rows: ConnectionRecord[]): ConnectionRecord[] {
  const liveKeys = new Set(
    rows
      .filter((row) => row.status !== 'Disconnected')
      .map((row) => `${row.providerCode}:${row.accountRef}`),
  );
  return rows.filter(
    (row) =>
      row.status !== 'Disconnected' ||
      !liveKeys.has(`${row.providerCode}:${row.accountRef}`),
  );
}
