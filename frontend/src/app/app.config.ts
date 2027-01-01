import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';

import { routes } from './app.routes';
import {
  credentialsInterceptor,
  csrfInterceptor,
  sessionErrorInterceptor,
} from './core/http.interceptors';
import { SessionStore } from './core/session';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(
      withInterceptors([
        credentialsInterceptor,
        csrfInterceptor,
        sessionErrorInterceptor,
      ]),
    ),
    provideAppInitializer(() => inject(SessionStore).bootstrap()),
  ],
};
