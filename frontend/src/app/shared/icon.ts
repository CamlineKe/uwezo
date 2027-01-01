import { ChangeDetectionStrategy, Component, input } from '@angular/core';

export type IconName =
  | 'businesses'
  | 'overview'
  | 'transactions'
  | 'connections'
  | 'readiness'
  | 'consent'
  | 'profile'
  | 'logout'
  | 'collapse'
  | 'expand'
  | 'plus'
  | 'alert'
  | 'check'
  | 'clock';

@Component({
  selector: 'app-icon',
  templateUrl: './icon.html',
  styleUrl: './icon.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Icon {
  readonly name = input.required<IconName>();
  readonly size = input<'sm' | 'md' | 'lg'>('md');
}
