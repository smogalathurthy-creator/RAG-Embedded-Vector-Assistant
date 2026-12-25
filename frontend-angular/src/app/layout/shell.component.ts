import { BreakpointObserver, Breakpoints } from '@angular/cdk/layout';
import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenav, MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from '../core/services/auth.service';
import { ThemeService } from '../core/services/theme.service';
import { NAV_ITEMS } from './nav-items';

/** Responsive application shell: side navigation (drawer on mobile), toolbar and routed content. */
@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet, RouterLink, RouterLinkActive, MatSidenavModule, MatToolbarModule, MatListModule,
    MatIconModule, MatButtonModule, MatMenuModule, MatTooltipModule
  ],
  template: `
    <mat-sidenav-container class="container">
      <mat-sidenav #drawer class="sidenav" [mode]="isHandset() ? 'over' : 'side'" [opened]="!isHandset()">
        <div class="brand">
          <img src="favicon.svg" alt="" width="32" height="32" />
          <div>
            <div class="brand-title">Vector Assistant</div>
            <div class="brand-sub">RAG Embedded</div>
          </div>
        </div>
        <mat-nav-list>
          @for (item of navItems(); track item.route) {
            <a mat-list-item [routerLink]="item.route" routerLinkActive #rla="routerLinkActive"
               [activated]="rla.isActive" (click)="closeOnMobile(drawer)">
              <mat-icon matListItemIcon class="material-icons-outlined">{{ item.icon }}</mat-icon>
              <span matListItemTitle>{{ item.label }}</span>
            </a>
          }
        </mat-nav-list>
      </mat-sidenav>

      <mat-sidenav-content>
        <mat-toolbar class="toolbar">
          @if (isHandset()) {
            <button mat-icon-button aria-label="Toggle navigation" (click)="drawer.toggle()">
              <mat-icon>menu</mat-icon>
            </button>
          }
          <span class="title">RAG Embedded Vector Assistant</span>
          <span class="spacer"></span>
          <button mat-icon-button (click)="theme.toggle()" [matTooltip]="theme.dark() ? 'Light mode' : 'Dark mode'"
                  aria-label="Toggle theme">
            <mat-icon>{{ theme.dark() ? 'light_mode' : 'dark_mode' }}</mat-icon>
          </button>
          <button mat-button [matMenuTriggerFor]="userMenu" aria-label="User menu">
            <mat-icon>account_circle</mat-icon>
            <span class="user">{{ auth.username() }}</span>
          </button>
          <mat-menu #userMenu="matMenu">
            <div class="menu-roles" mat-menu-item disabled>Roles: {{ auth.roles().join(', ') }}</div>
            <button mat-menu-item routerLink="/settings"><mat-icon>settings</mat-icon>Settings</button>
            <button mat-menu-item (click)="auth.logout()"><mat-icon>logout</mat-icon>Sign out</button>
          </mat-menu>
        </mat-toolbar>
        <main>
          <router-outlet />
        </main>
      </mat-sidenav-content>
    </mat-sidenav-container>
  `,
  styles: `
    .container { height: 100vh; }
    .sidenav { width: 248px; border-right: 1px solid var(--mat-sys-outline-variant); }
    .brand { display: flex; align-items: center; gap: 12px; padding: 20px 16px 12px; }
    .brand-title { font: var(--mat-sys-title-medium); }
    .brand-sub { font: var(--mat-sys-label-small); color: var(--mat-sys-on-surface-variant); }
    .toolbar {
      position: sticky; top: 0; z-index: 2;
      background: var(--mat-sys-surface-container); border-bottom: 1px solid var(--mat-sys-outline-variant);
    }
    .title { font: var(--mat-sys-title-medium); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .user { margin-left: 6px; }
    @media (max-width: 600px) { .user, .title { display: none; } }
  `
})
export class ShellComponent {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  private readonly breakpoints = inject(BreakpointObserver);

  protected readonly isHandset = toSignal(
    this.breakpoints.observe([Breakpoints.Handset, Breakpoints.TabletPortrait]).pipe(map((r) => r.matches)),
    { initialValue: false }
  );

  protected readonly navItems = computed(() => NAV_ITEMS.filter((i) => !i.adminOnly || this.auth.isAdmin()));

  protected closeOnMobile(drawer: MatSidenav): void {
    if (this.isHandset()) {
      void drawer.close();
    }
  }
}
