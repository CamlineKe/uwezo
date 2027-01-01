import { Routes } from '@angular/router';

import {
  dirtyFormGuard,
  guestGuard,
  institutionGuard,
  ownerGuard,
} from './core/session.guard';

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
    canActivate: [ownerGuard],
    canDeactivate: [dirtyFormGuard],
    loadComponent: () =>
      import('./business/businesses-page').then((m) => m.BusinessesPage),
    title: 'Businesses',
  },
  {
    path: 'businesses/:businessId/connections',
    canActivate: [ownerGuard],
    canDeactivate: [dirtyFormGuard],
    loadComponent: () =>
      import('./connect/connections-page').then((m) => m.ConnectionsPage),
    title: 'Connections',
  },
  {
    path: 'businesses/:businessId/transactions',
    canActivate: [ownerGuard],
    loadComponent: () =>
      import('./transactions/transactions-page').then((m) => m.TransactionsPage),
    title: 'Transactions',
  },
  {
    path: 'businesses/:businessId/overview',
    canActivate: [ownerGuard],
    loadComponent: () =>
      import('./overview/overview-page').then((m) => m.OverviewPage),
    title: 'Overview',
  },
  {
    path: 'businesses/:businessId/readiness',
    canActivate: [ownerGuard],
    loadComponent: () =>
      import('./readiness/readiness-page').then((m) => m.ReadinessPage),
    title: 'Readiness',
  },
  {
    path: 'businesses/:businessId/consent',
    canActivate: [ownerGuard],
    canDeactivate: [dirtyFormGuard],
    loadComponent: () =>
      import('./consent/consent-page').then((m) => m.ConsentPage),
    title: 'Consent',
  },
  {
    path: 'portal/profile',
    canActivate: [institutionGuard],
    loadComponent: () =>
      import('./portal/portal-page').then((m) => m.PortalPage),
    title: 'Profile',
  },
  { path: '**', redirectTo: 'businesses' },
];
