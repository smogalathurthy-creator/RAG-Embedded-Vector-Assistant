import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  it('stores the session after login and exposes roles', () => {
    service.login({ username: 'admin', password: 'secret' }).subscribe();
    const req = http.expectOne('/api/auth/login');
    expect(req.request.method).toBe('POST');
    req.flush({ accessToken: 'jwt', tokenType: 'Bearer', expiresIn: 3600, username: 'admin', roles: ['ADMIN', 'USER'] });

    expect(service.isAuthenticated()).toBeTrue();
    expect(service.isAdmin()).toBeTrue();
    expect(service.token).toBe('jwt');
  });

  it('treats expired tokens as logged out', () => {
    service.login({ username: 'u', password: 'p' }).subscribe();
    http.expectOne('/api/auth/login').flush({ accessToken: 'jwt', tokenType: 'Bearer', expiresIn: -1, username: 'u', roles: ['USER'] });
    expect(service.isAuthenticated()).toBeFalse();
    expect(service.token).toBeNull();
  });

  it('clears the session on logout', () => {
    service.login({ username: 'u', password: 'p' }).subscribe();
    http.expectOne('/api/auth/login').flush({ accessToken: 'jwt', tokenType: 'Bearer', expiresIn: 60, username: 'u', roles: ['USER'] });
    service.logout(false);
    expect(service.isAuthenticated()).toBeFalse();
    expect(sessionStorage.getItem('rag.session')).toBeNull();
  });
});
