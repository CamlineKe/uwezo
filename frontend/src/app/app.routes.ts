import { Routes } from '@angular/router';

import { dirtyFormGuard, guestGuard, sessionGuard } from './core/session.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'businesses' },
  {
    path: 'login',
    canActivate: [guestGuard],
    canDeactivate: [dirtyFormGuard],
    loadComponent: () => import('./access/login-page').then((m) => m.LoginPage),
    title: 'Log in',
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    canDeactivate: [dirtyFormGuard],
    loadComponent: () =>
      import('./access/register-page').then((m) => m.RegisterPage),
    title: 'Register',
  },
  {
    path: 'businesses',
    canActivate: [sessionGuard],
    canDeactivate: [dirtyFormGuard],
    loadComponent: () =>
      import('./business/businesses-page').then((m) => m.BusinessesPage),
    title: 'Businesses',
  },
  {
    path: 'businesses/:businessId/connections',
    canActivate: [sessionGuard],
    canDeactivate: [dirtyFormGuard],
    loadComponent: () =>
      import('./connect/connections-page').then((m) => m.ConnectionsPage),
    title: 'Connections',
  },
  {
    path: 'businesses/:businessId/transactions',
    canActivate: [sessionGuard],
    loadComponent: () =>
      import('./transactions/transactions-page').then((m) => m.TransactionsPage),
    title: 'Transactions',
  },
  {
    path: 'businesses/:businessId/overview',
    canActivate: [sessionGuard],
    loadComponent: () =>
      import('./overview/overview-page').then((m) => m.OverviewPage),
    title: 'Overview',
  },
  { path: '**', redirectTo: 'businesses' },
];
