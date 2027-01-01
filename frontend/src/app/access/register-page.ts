import {
  ChangeDetectionStrategy,
  Component,
  HostListener,
  inject,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { DirtyForm } from '../core/session.guard';
import { fieldMessage, readProblem } from '../core/problem';
import { SessionStore } from '../core/session';
import { Alert } from '../shared/alert';
import { Button } from '../shared/button';
import { Field } from '../shared/field';
import { AccessClient } from './access.client';

@Component({
  selector: 'app-register-page',
  imports: [ReactiveFormsModule, RouterLink, Alert, Button, Field],
  templateUrl: './register-page.html',
  styleUrls: ['./auth-layout.css', './register-page.css'],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RegisterPage implements DirtyForm {
  private readonly forms = inject(NonNullableFormBuilder);
  private readonly access = inject(AccessClient);
  private readonly session = inject(SessionStore);
  private readonly router = inject(Router);

  readonly form = this.forms.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
  });
  readonly submitting = signal(false);
  readonly formError = signal('');
  readonly emailError = signal('');
  readonly passwordError = signal('');

  isDirty(): boolean {
    return this.form.dirty && !this.submitting();
  }

  @HostListener('window:beforeunload', ['$event'])
  onBeforeUnload(event: BeforeUnloadEvent): void {
    if (this.isDirty()) {
      event.preventDefault();
    }
  }

  submit(): void {
    this.form.markAllAsTouched();
    this.emailError.set(this.localError('email'));
    this.passwordError.set(this.localError('password'));
    this.formError.set('');
    if (this.form.invalid || this.submitting()) {
      this.focusFirstInvalid();
      return;
    }
    this.submitting.set(true);
    const { email, password } = this.form.getRawValue();
    this.access.register(email, password).subscribe({
      next: (record) => {
        this.session.accept(record);
        this.form.markAsPristine();
        void this.router.navigateByUrl('/businesses');
      },
      error: (error: unknown) => {
        this.submitting.set(false);
        this.applyProblem(error);
      },
    });
  }

  private localError(control: 'email' | 'password'): string {
    const field = this.form.controls[control];
    if (!field.touched || field.valid) {
      return '';
    }
    if (field.hasError('required')) {
      return control === 'email' ? 'Enter an email.' : 'Enter a password.';
    }
    if (field.hasError('minlength')) {
      return 'Use at least 8 characters.';
    }
    return 'Enter a valid email.';
  }

  private applyProblem(error: unknown): void {
    const problem = readProblem(error);
    this.emailError.set(fieldMessage(problem, 'email'));
    this.passwordError.set(fieldMessage(problem, 'password'));
    if (!this.emailError() && !this.passwordError()) {
      this.formError.set(problem?.detail ?? 'Register failed.');
    }
    this.focusFirstInvalid();
  }

  private focusFirstInvalid(): void {
    const id = this.emailError()
      ? 'register-email'
      : this.passwordError()
        ? 'register-password'
        : '';
    if (!id) {
      return;
    }
    document.getElementById(id)?.focus();
  }
}
