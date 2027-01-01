import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  HostListener,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { fieldMessage, readProblem } from '../core/problem';
import { DirtyForm } from '../core/session.guard';
import {
  ReadinessClient,
  ReadinessProfileRecord,
} from '../readiness/readiness.client';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { Field } from '../shared/field';
import { Modal } from '../shared/modal';
import { PageHeader } from '../shared/page-header';
import { StatusBadge, StatusTone } from '../shared/status-badge';
import {
  ConsentClient,
  ConsentDurationDays,
  ConsentGrantPayload,
  ConsentRecord,
  ConsentStatus,
  FinancialInstitutionRecord,
} from './consent.client';

type FetchState = 'idle' | 'loading' | 'ready' | 'revalidating' | 'error';
type DurationMode = '7' | '30' | '90' | 'custom';

@Component({
  selector: 'app-consent-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    Alert,
    Button,
    Field,
    Modal,
    PageHeader,
    StatusBadge,
  ],
  templateUrl: './consent-page.html',
  styleUrl: './consent-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConsentPage implements OnInit, DirtyForm {
  private readonly forms = inject(NonNullableFormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly consentApi = inject(ConsentClient);
  private readonly readinessApi = inject(ReadinessClient);

  readonly businessId = this.route.snapshot.paramMap.get('businessId') ?? '';
  readonly form = this.forms.group({
    profileId: ['', Validators.required],
    institutionId: ['', Validators.required],
    purpose: ['', Validators.required],
    durationMode: this.forms.control<DurationMode>('30'),
    expiresAt: [''],
  });

  readonly fetchState = signal<FetchState>('idle');
  readonly profiles = signal<ReadinessProfileRecord[]>([]);
  readonly institutions = signal<FinancialInstitutionRecord[]>([]);
  readonly consents = signal<ConsentRecord[]>([]);
  readonly useLocalTime = signal(false);

  readonly submitting = signal(false);
  readonly revoking = signal(false);
  readonly revokeTarget = signal<ConsentRecord | null>(null);

  readonly loadError = signal('');
  readonly formError = signal('');
  readonly notice = signal('');
  readonly profileError = signal('');
  readonly institutionError = signal('');
  readonly purposeError = signal('');
  readonly expiresAtError = signal('');

  ngOnInit(): void {
    this.load();
  }

  isDirty(): boolean {
    return this.form.dirty && !this.submitting();
  }

  @HostListener('window:beforeunload', ['$event'])
  onBeforeUnload(event: BeforeUnloadEvent): void {
    if (this.isDirty()) {
      event.preventDefault();
    }
  }

  load(): void {
    const hasData =
      this.consents().length > 0 ||
      this.profiles().length > 0 ||
      this.fetchState() === 'ready';
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.loadError.set('');

    forkJoin({
      profiles: this.readinessApi.list(this.businessId),
      institutions: this.consentApi.listInstitutions(),
      consents: this.consentApi.list(this.businessId),
    }).subscribe({
      next: ({ profiles, institutions, consents }) => {
        this.profiles.set(profiles);
        this.institutions.set(institutions);
        this.consents.set(consents);
        if (!this.form.controls.profileId.value && profiles.length > 0) {
          this.form.controls.profileId.setValue(profiles[0].id);
        }
        if (
          !this.form.controls.institutionId.value &&
          institutions.length > 0
        ) {
          this.form.controls.institutionId.setValue(institutions[0].id);
        }
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.fetchState.set('error');
        this.loadError.set(problem?.detail ?? 'Consent records could not load.');
      },
    });
  }

  submit(): void {
    if (this.submitting()) {
      return;
    }
    this.clearFormErrors();
    this.notice.set('');
    this.form.markAllAsTouched();

    const raw = this.form.getRawValue();
    const trimmedPurpose = raw.purpose.trim();

    if (!raw.profileId) {
      this.profileError.set('Choose a Financing-readiness profile.');
    }
    if (!raw.institutionId) {
      this.institutionError.set('Choose a Financial institution.');
    }
    if (!trimmedPurpose) {
      this.purposeError.set('Enter the Consent purpose.');
    }

    const payload = this.buildGrantPayload(
      raw.institutionId,
      trimmedPurpose,
      raw.durationMode,
      raw.expiresAt,
    );

    if (
      this.profileError() ||
      this.institutionError() ||
      this.purposeError() ||
      this.expiresAtError() ||
      !payload
    ) {
      this.focusFirstInvalid();
      return;
    }

    this.submitting.set(true);
    this.consentApi.grant(raw.profileId, payload).subscribe({
      next: (created) => {
        this.consents.update((rows) => [
          created,
          ...rows.filter((row) => row.id !== created.id),
        ]);
        this.submitting.set(false);
        this.form.controls.purpose.reset('');
        this.form.controls.expiresAt.reset('');
        this.form.markAsPristine();
        this.notice.set(`Consent granted to ${created.institutionName}.`);
      },
      error: (error: unknown) => {
        this.submitting.set(false);
        this.applyGrantProblem(error);
      },
    });
  }

  openRevoke(consent: ConsentRecord): void {
    if (this.revoking()) {
      return;
    }
    this.formError.set('');
    this.notice.set('');
    this.revokeTarget.set(consent);
  }

  closeRevoke(): void {
    if (this.revoking()) {
      return;
    }
    this.revokeTarget.set(null);
  }

  confirmRevoke(): void {
    const target = this.revokeTarget();
    if (!target || this.revoking()) {
      return;
    }
    this.revoking.set(true);
    this.formError.set('');
    this.notice.set('');
    this.consentApi.revoke(target.id).subscribe({
      next: (updated) => {
        this.consents.update((rows) =>
          rows.map((row) => (row.id === updated.id ? updated : row)),
        );
        this.revoking.set(false);
        this.revokeTarget.set(null);
        this.notice.set(`Consent revoked for ${updated.institutionName}.`);
      },
      error: (error: unknown) => {
        this.revoking.set(false);
        this.revokeTarget.set(null);
        const problem = readProblem(error);
        this.formError.set(problem?.detail ?? 'Consent revoke failed.');
        if (error instanceof HttpErrorResponse && error.status === 409) {
          this.load();
        }
      },
    });
  }

  toggleTimeZone(): void {
    this.useLocalTime.update((value) => !value);
  }

  statusTone(status: ConsentStatus): StatusTone {
    if (status === 'Live') {
      return 'success';
    }
    if (status === 'Expired') {
      return 'warning';
    }
    return 'neutral';
  }

  profileLabel(profile: ReadinessProfileRecord): string {
    return `${profile.period} (${profile.status}) - ${this.formatTimestamp(profile.generatedAt)}`;
  }

  profileSummary(profileId: string): string {
    const match = this.profiles().find((item) => item.id === profileId);
    if (!match) {
      return profileId;
    }
    return `${match.period} (${match.status})`;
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

  private buildGrantPayload(
    institutionId: string,
    purpose: string,
    durationMode: DurationMode,
    expiresAtRaw: string,
  ): ConsentGrantPayload | null {
    if (durationMode !== 'custom') {
      const durationDays = Number(durationMode) as ConsentDurationDays;
      return {
        institutionId,
        purpose,
        durationDays,
        expiresAt: null,
      };
    }
    if (!expiresAtRaw) {
      this.expiresAtError.set('Choose a future end date.');
      return null;
    }
    const parsed = new Date(expiresAtRaw);
    if (Number.isNaN(parsed.getTime()) || parsed.getTime() <= Date.now()) {
      this.expiresAtError.set('End date must be in the future.');
      return null;
    }
    return {
      institutionId,
      purpose,
      durationDays: null,
      expiresAt: parsed.toISOString(),
    };
  }

  private applyGrantProblem(error: unknown): void {
    const problem = readProblem(error);
    this.profileError.set(fieldMessage(problem, 'profileId'));
    this.institutionError.set(fieldMessage(problem, 'institutionId'));
    this.purposeError.set(fieldMessage(problem, 'purpose'));
    this.expiresAtError.set(fieldMessage(problem, 'expiresAt'));

    if (error instanceof HttpErrorResponse && error.status === 409) {
      this.formError.set(
        problem?.detail ??
          'A live Consent already exists for this profile and institution.',
      );
      return;
    }
    if (error instanceof HttpErrorResponse && error.status === 403) {
      this.formError.set(
        problem?.detail ?? 'Only the MSME owner can grant Consent.',
      );
      return;
    }
    if (
      !this.profileError() &&
      !this.institutionError() &&
      !this.purposeError() &&
      !this.expiresAtError()
    ) {
      this.formError.set(problem?.detail ?? 'Consent grant failed.');
    }
    this.focusFirstInvalid();
  }

  private clearFormErrors(): void {
    this.formError.set('');
    this.profileError.set('');
    this.institutionError.set('');
    this.purposeError.set('');
    this.expiresAtError.set('');
  }

  private focusFirstInvalid(): void {
    const id = this.profileError()
      ? 'consent-profile'
      : this.institutionError()
        ? 'consent-institution'
        : this.purposeError()
          ? 'consent-purpose'
          : this.expiresAtError()
            ? 'consent-expires-at'
            : '';
    if (!id) {
      return;
    }
    document.getElementById(id)?.focus();
  }
}
