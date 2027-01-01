import { inject } from '@angular/core';
import { CanActivateFn, CanDeactivateFn, Router } from '@angular/router';

import { SessionRole, SessionStore } from './session';

export interface DirtyForm {
  isDirty(): boolean;
}

export const sessionGuard: CanActivateFn = async () => {
  const session = inject(SessionStore);
  const router = inject(Router);
  await ensureBootstrapped(session);
  if (session.authenticated()) {
    return true;
  }
  return router.createUrlTree(['/login']);
};

export const ownerGuard: CanActivateFn = async () => {
  const session = inject(SessionStore);
  const router = inject(Router);
  await ensureBootstrapped(session);
  if (!session.authenticated()) {
    return router.createUrlTree(['/login']);
  }
  if (session.isOwner()) {
    return true;
  }
  return router.createUrlTree([homeRouteFor(session.role())]);
};

export const institutionGuard: CanActivateFn = async () => {
  const session = inject(SessionStore);
  const router = inject(Router);
  await ensureBootstrapped(session);
  if (!session.authenticated()) {
    return router.createUrlTree(['/login']);
  }
  if (session.isInstitution()) {
    return true;
  }
  return router.createUrlTree([homeRouteFor(session.role())]);
};

export const guestGuard: CanActivateFn = async () => {
  const session = inject(SessionStore);
  const router = inject(Router);
  await ensureBootstrapped(session);
  if (session.authenticated()) {
    return router.createUrlTree([homeRouteFor(session.role())]);
  }
  return true;
};

export const dirtyFormGuard: CanDeactivateFn<DirtyForm> = (component) => {
  if (!component.isDirty()) {
    return true;
  }
  return window.confirm('Leave this page and lose unsaved values?');
};

function homeRouteFor(role: SessionRole | null): string {
  return role === 'FINANCIAL_INSTITUTION' ? '/portal/profile' : '/businesses';
}

async function ensureBootstrapped(session: SessionStore): Promise<void> {
  if (session.state() === 'bootstrapping') {
    await session.bootstrap();
  }
}
