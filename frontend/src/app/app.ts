import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';

import { AccessClient } from './access/access.client';
import { SessionStore } from './core/session';
import { Button } from './shared/button';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, Button],
  templateUrl: './app.html',
  styleUrl: './app.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  private readonly session = inject(SessionStore);
  private readonly access = inject(AccessClient);
  private readonly router = inject(Router);

  readonly authenticated = this.session.authenticated;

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
