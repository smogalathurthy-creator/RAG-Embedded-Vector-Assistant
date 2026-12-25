import { HttpBackend, HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';

const OVERRIDE_KEY = 'rag.apiBaseUrl';

interface RuntimeConfig {
  apiBaseUrl?: string;
}

/**
 * Resolves the backend base URL at runtime (12-factor): a user override from Settings wins,
 * then /config.json (written by Docker/Azure at deploy time), then the build-time default.
 */
@Injectable({ providedIn: 'root' })
export class AppConfigService {
  // HttpBackend bypasses interceptors so loading config never depends on auth state.
  private readonly http = new HttpClient(inject(HttpBackend));
  private runtimeBaseUrl = environment.defaultApiBaseUrl;

  /** Loads /config.json; failures fall back to defaults so the UI always boots. */
  async load(): Promise<void> {
    try {
      const config = await firstValueFrom(this.http.get<RuntimeConfig>('config.json'));
      if (typeof config?.apiBaseUrl === 'string') {
        this.runtimeBaseUrl = config.apiBaseUrl;
      }
    } catch {
      console.warn('config.json not found; using default API base URL');
    }
  }

  get apiBaseUrl(): string {
    const override = localStorage.getItem(OVERRIDE_KEY);
    return AppConfigService.normalize(override ?? this.runtimeBaseUrl);
  }

  get runtimeDefault(): string {
    return AppConfigService.normalize(this.runtimeBaseUrl);
  }

  setOverride(url: string | null): void {
    if (url && url.trim()) {
      localStorage.setItem(OVERRIDE_KEY, AppConfigService.normalize(url));
    } else {
      localStorage.removeItem(OVERRIDE_KEY);
    }
  }

  /** Builds an absolute API URL from a path such as `/api/documents`. */
  url(path: string): string {
    return `${this.apiBaseUrl}${path.startsWith('/') ? path : '/' + path}`;
  }

  static normalize(url: string): string {
    return (url ?? '').trim().replace(/\/+$/, '');
  }
}
