import { Component, input } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';

/** KPI tile used on the dashboard and monitoring pages. */
@Component({
  selector: 'app-stat-card',
  imports: [MatCardModule, MatIconModule],
  template: `
    <mat-card appearance="outlined" class="stat">
      <div class="icon"><mat-icon class="material-icons-outlined">{{ icon() }}</mat-icon></div>
      <div>
        <div class="label">{{ label() }}</div>
        <div class="value">{{ value() }}</div>
        @if (hint()) { <div class="hint">{{ hint() }}</div> }
      </div>
    </mat-card>
  `,
  styles: `
    .stat { display: flex; flex-direction: row; align-items: center; gap: 16px; padding: 20px; height: 100%; box-sizing: border-box; }
    .icon {
      width: 48px; height: 48px; border-radius: 12px; display: grid; place-items: center;
      background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container);
    }
    .label { font: var(--mat-sys-label-large); color: var(--mat-sys-on-surface-variant); }
    .value { font: var(--mat-sys-headline-medium); }
    .hint { font: var(--mat-sys-body-small); color: var(--mat-sys-on-surface-variant); }
  `
})
export class StatCardComponent {
  readonly label = input.required<string>();
  readonly value = input.required<string | number>();
  readonly icon = input('insights');
  readonly hint = input<string>('');
}
