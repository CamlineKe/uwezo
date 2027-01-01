import { inject } from '@angular/core';
import { CanActivateFn, CanDeactivateFn, Router } from '@angular/router';

import { SessionStore } from './session';

export interface DirtyForm {
  isDirty(): boolean;
}

export const sessionGuard: CanActivateFn = async () => {
  const session = inject(SessionStore);
  const router = inject(Router);
  if (session.state() === 'bootstrapping') {
    await session.bootstrap();
  }
  if (session.authenticated()) {
    return true;
  }
  return router.createUrlTree(['/login']);
};

export const guestGuard: CanActivateFn = async () => {
  const session = inject(SessionStore);
  const router = inject(Router);
  if (session.state() === 'bootstrapping') {
    await session.bootstrap();
  }
  if (session.authenticated()) {
    return router.createUrlTree(['/businesses']);
  }
  return true;
};

export const dirtyFormGuard: CanDeactivateFn<DirtyForm> = (component) => {
  if (!component.isDirty()) {
    return true;
  }
  return window.confirm('Leave this page and lose unsaved values?');
};
