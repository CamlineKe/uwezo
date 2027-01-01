import {
  ChangeDetectionStrategy,
  Component,
  HostListener,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { DirtyForm } from '../core/session.guard';
import { fieldMessage, readProblem } from '../core/problem';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { Field } from '../shared/field';
import { PageHeader } from '../shared/page-header';
import { BusinessClient, BusinessRecord } from './business.client';

type FetchState = 'idle' | 'loading' | 'ready' | 'revalidating' | 'error';

@Component({
  selector: 'app-businesses-page',
  imports: [ReactiveFormsModule, RouterLink, Alert, Button, Field, PageHeader],
  templateUrl: './businesses-page.html',
  styleUrl: './businesses-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessesPage implements OnInit, DirtyForm {
  private readonly forms = inject(NonNullableFormBuilder);
  private readonly businessesApi = inject(BusinessClient);

  readonly form = this.forms.group({
    name: ['', Validators.required],
  });
  readonly fetchState = signal<FetchState>('idle');
  readonly businesses = signal<BusinessRecord[]>([]);
  readonly submitting = signal(false);
  readonly formError = signal('');
  readonly nameError = signal('');
  readonly listError = signal('');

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
    const hasData = this.businesses().length > 0 || this.fetchState() === 'ready';
    this.fetchState.set(hasData ? 'revalidating' : 'loading');
    this.listError.set('');
    this.businessesApi.list().subscribe({
      next: (rows) => {
        this.businesses.set(rows);
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        const problem = readProblem(error);
        this.fetchState.set('error');
        this.listError.set(problem?.detail ?? 'Business list failed.');
      },
    });
  }

  submit(): void {
    this.form.markAllAsTouched();
    this.nameError.set(this.form.controls.name.invalid ? 'Enter a Business name.' : '');
    this.formError.set('');
    if (this.form.invalid || this.submitting()) {
      document.getElementById('business-name')?.focus();
      return;
    }
    this.submitting.set(true);
    this.businessesApi.create(this.form.controls.name.value).subscribe({
      next: (created) => {
        this.businesses.update((rows) => [...rows, created]);
        this.form.reset({ name: '' });
        this.submitting.set(false);
        this.fetchState.set('ready');
      },
      error: (error: unknown) => {
        this.submitting.set(false);
        const problem = readProblem(error);
        this.nameError.set(fieldMessage(problem, 'name'));
        if (!this.nameError()) {
          this.formError.set(problem?.detail ?? 'Create Business failed.');
        }
        document.getElementById('business-name')?.focus();
      },
    });
  }
}
