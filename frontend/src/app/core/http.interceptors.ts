import {
  HttpContextToken,
  HttpErrorResponse,
  HttpInterceptorFn,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';

import { API_BASE_URL } from './api-base';
import { readProblem } from './problem';
import { SessionStore } from './session';

const CSRF_RETRIED = new HttpContextToken(() => false);

export const credentialsInterceptor: HttpInterceptorFn = (req, next) => {
  const apiBase = inject(API_BASE_URL);
  const url = req.url.startsWith('http') ? req.url : `${apiBase}${req.url}`;
  return next(req.clone({ url, withCredentials: true }));
};

export const csrfInterceptor: HttpInterceptorFn = (req, next) => {
  const method = req.method.toUpperCase();
  if (method === 'GET' || method === 'HEAD' || method === 'OPTIONS') {
    return next(req);
  }
  const token = inject(SessionStore).csrfToken();
  if (!token) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { 'X-CSRF-TOKEN': token } }));
};

export const sessionErrorInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(SessionStore);
  const router = inject(Router);
  return next(req).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse)) {
        return throwError(() => error);
      }
      const problem = readProblem(error);
      if (error.status === 401 && !req.url.includes('/api/auth/login')) {
        session.markReauth();
        if (!req.url.includes('/api/auth/session')) {
          void router.navigateByUrl('/login');
        }
        return throwError(() => error);
      }
      if (
        error.status === 403 &&
        problem?.type === 'csrf' &&
        !req.context.get(CSRF_RETRIED)
      ) {
        return from(session.bootstrap()).pipe(
          switchMap(() =>
            next(
              req.clone({
                context: req.context.set(CSRF_RETRIED, true),
                setHeaders: session.csrfToken()
                  ? { 'X-CSRF-TOKEN': session.csrfToken() }
                  : {},
              }),
            ),
          ),
        );
      }
      return throwError(() => error);
    }),
  );
};
