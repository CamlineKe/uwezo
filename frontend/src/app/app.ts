import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  NavigationEnd,
  Router,
  RouterLink,
  RouterLinkActive,
  RouterOutlet,
} from '@angular/router';
import { filter, map } from 'rxjs';

import { AccessClient } from './access/access.client';
import { SessionStore } from './core/session';
import { Icon, IconName } from './shared/icon';

interface NavItem {
  readonly label: string;
  readonly icon: IconName;
  readonly commands: readonly string[];
  readonly exact: boolean;
}

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon],
  templateUrl: './app.html',
  styleUrl: './app.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  private readonly session = inject(SessionStore);
  private readonly access = inject(AccessClient);
  private readonly router = inject(Router);
  private readonly currentUrl = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );

  readonly authenticated = this.session.authenticated;
  readonly sidebarCollapsed = signal(false);
  readonly activeBusinessId = computed(() =>
    extractBusinessId(this.currentUrl()),
  );
  readonly homeRoute = computed(() =>
    this.session.isInstitution() ? '/portal/profile' : '/businesses',
  );
  readonly navAriaLabel = computed(() =>
    this.session.isInstitution() ? 'Institution' : 'Owner',
  );
  readonly navItems = computed<readonly NavItem[]>(() => {
    if (this.session.isInstitution()) {
      return [
        {
          label: 'Profile',
          icon: 'profile',
          commands: ['/portal/profile'],
          exact: false,
        },
      ];
    }
    const businessId = this.activeBusinessId();
    const items: NavItem[] = [
      {
        label: 'Businesses',
        icon: 'businesses',
        commands: ['/businesses'],
        exact: true,
      },
    ];
    if (businessId) {
      items.push(
        {
          label: 'Overview',
          icon: 'overview',
          commands: ['/businesses', businessId, 'overview'],
          exact: false,
        },
        {
          label: 'Transactions',
          icon: 'transactions',
          commands: ['/businesses', businessId, 'transactions'],
          exact: false,
        },
        {
          label: 'Connections',
          icon: 'connections',
          commands: ['/businesses', businessId, 'connections'],
          exact: false,
        },
        {
          label: 'Readiness',
          icon: 'readiness',
          commands: ['/businesses', businessId, 'readiness'],
          exact: false,
        },
        {
          label: 'Consent',
          icon: 'consent',
          commands: ['/businesses', businessId, 'consent'],
          exact: false,
        },
      );
    }
    return items;
  });
  readonly mobileNavItems = computed<readonly NavItem[]>(() => {
    const items = this.navItems();
    return items.length > 5 ? items.slice(-5) : items;
  });

  toggleSidebar(): void {
    this.sidebarCollapsed.update((collapsed) => !collapsed);
  }

  logout(): void {
    this.access.logout().subscribe({
      next: () => {
        this.session.markSignedOut();
        void this.router.navigateByUrl('/login');
      },
      error: () => {
        this.session.markSignedOut();
        void this.router.navigateByUrl('/login');
      },
    });
  }
}

function extractBusinessId(url: string): string {
  const match = /^\/businesses\/([^/?#]+)/.exec(url);
  return match?.[1] ?? '';
}
