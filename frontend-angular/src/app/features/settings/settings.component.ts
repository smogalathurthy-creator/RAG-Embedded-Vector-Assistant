import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { AppConfigService } from '../../core/services/app-config.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { ThemeService } from '../../core/services/theme.service';

/** User preferences: API endpoint override, theme and session information. */
@Component({
  selector: 'app-settings',
  imports: [FormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatSlideToggleModule, MatIconModule],
  template: `
    <div class="page">
      <div class="page-header"><div><h1>Settings</h1><p>Preferences are stored locally in this browser.</p></div></div>
      <div class="grid-2">
        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>API connection</mat-card-title></mat-card-header>
          <mat-card-content>
            <p class="muted">Leave empty to use the deployment default ({{ config.runtimeDefault || 'same origin' }}).</p>
            <mat-form-field appearance="outline" class="full-width">
              <mat-label>API base URL</mat-label>
              <input matInput [(ngModel)]="apiUrl" placeholder="https://my-api.azurewebsites.net" />
            </mat-form-field>
            <div class="row">
              <button mat-flat-button (click)="saveApi()">Save</button>
              <button mat-button (click)="resetApi()">Reset to default</button>
              <a mat-button [href]="config.url('/swagger-ui.html')" target="_blank" rel="noopener">
                <mat-icon>open_in_new</mat-icon>Swagger UI
              </a>
            </div>
          </mat-card-content>
        </mat-card>

        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>Appearance</mat-card-title></mat-card-header>
          <mat-card-content>
            <mat-slide-toggle [checked]="theme.dark()" (change)="theme.setDark($event.checked)">Dark mode</mat-slide-toggle>
          </mat-card-content>
        </mat-card>

        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>Account</mat-card-title></mat-card-header>
          <mat-card-content>
            <p>Signed in as <strong>{{ auth.username() }}</strong></p>
            <p>Roles: {{ auth.roles().join(', ') }}</p>
            <button mat-stroked-button (click)="auth.logout()"><mat-icon>logout</mat-icon>Sign out</button>
          </mat-card-content>
        </mat-card>

        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>RAG configuration</mat-card-title></mat-card-header>
          <mat-card-content>
            <p class="muted">Retrieval parameters are server-side (12-factor) and set through environment variables:</p>
            <ul class="mono">
              <li>RAG_CHUNK_SIZE=500 · RAG_CHUNK_OVERLAP=100</li>
              <li>RAG_VECTOR_WEIGHT=0.7 · RAG_KEYWORD_WEIGHT=0.3</li>
              <li>RAG_TOP_K=5 · RAG_MIN_SCORE=0.45</li>
              <li>COPILOT_MODEL=(account default) · embeddings: all-MiniLM-L6-v2 (384-d, local)</li>
            </ul>
          </mat-card-content>
        </mat-card>
      </div>
    </div>
  `,
  styles: `.row { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }`
})
export class SettingsComponent {
  protected readonly config = inject(AppConfigService);
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  private readonly notify = inject(NotificationService);

  protected apiUrl = localStorage.getItem('rag.apiBaseUrl') ?? '';

  saveApi(): void {
    const value = this.apiUrl.trim();
    if (value && !/^https?:\/\/[^\s]+$/i.test(value)) {
      this.notify.error('Enter a valid http(s) URL');
      return;
    }
    this.config.setOverride(value || null);
    this.notify.success('API URL saved');
  }

  resetApi(): void {
    this.apiUrl = '';
    this.config.setOverride(null);
    this.notify.success('API URL reset to default');
  }
}
