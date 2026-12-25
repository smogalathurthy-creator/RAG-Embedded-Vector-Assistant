import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { LoginRequest, LoginResponse } from '../models/api.models';
import { AppConfigService } from './app-config.service';

const SESSION_KEY = 'rag.session';

interface StoredSession {
  token: string;
  username: string;
  roles: string[];
  expiresAt: number;
}

/**
 * Handles JWT login/logout. The token lives in sessionStorage (cleared when the tab closes)
 * and expiry is checked client-side; the backend remains the source of truth for authorization.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly router = inject(Router);

  private readonly session = signal<StoredSession | null>(AuthService.restore());

  readonly username = computed(() => this.session()?.username ?? '');
  readonly roles = computed(() => this.session()?.roles ?? []);
  readonly isAdmin = computed(() => this.roles().includes('ADMIN'));

  login(request: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(this.config.url('/api/auth/login'), request).pipe(
      tap((res) => {
        const stored: StoredSession = {
          token: res.accessToken,
          username: res.username,
          roles: res.roles,
          expiresAt: Date.now() + res.expiresIn * 1000
        };
        sessionStorage.setItem(SESSION_KEY, JSON.stringify(stored));
        this.session.set(stored);
      })
    );
  }

  logout(redirect = true): void {
    sessionStorage.removeItem(SESSION_KEY);
    this.session.set(null);
    if (redirect) {
      void this.router.navigate(['/login']);
    }
  }

  isAuthenticated(): boolean {
    const current = this.session();
    if (!current) {
      return false;
    }
    if (current.expiresAt <= Date.now()) {
      this.logout(false);
      return false;
    }
    return true;
  }

  get token(): string | null {
    return this.isAuthenticated() ? this.session()!.token : null;
  }

  private static restore(): StoredSession | null {
    try {
      const raw = sessionStorage.getItem(SESSION_KEY);
      const parsed = raw ? (JSON.parse(raw) as StoredSession) : null;
      return parsed && parsed.expiresAt > Date.now() ? parsed : null;
    } catch {
      return null;
    }
  }
}
