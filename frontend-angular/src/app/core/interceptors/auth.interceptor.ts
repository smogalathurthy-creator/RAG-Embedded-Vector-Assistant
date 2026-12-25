import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AppConfigService } from '../services/app-config.service';
import { AuthService } from '../services/auth.service';

/** Attaches the bearer token only to requests targeting the configured API (never to third parties). */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const config = inject(AppConfigService);
  const token = auth.token;
  const base = config.apiBaseUrl;
  const isApiCall = base ? req.url.startsWith(base) : req.url.startsWith('/');
  if (!token || !isApiCall || req.url.endsWith('/api/auth/login')) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};
