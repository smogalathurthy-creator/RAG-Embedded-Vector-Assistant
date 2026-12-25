import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { token: 'abc' } }
      ]
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  it('adds bearer token to API calls', () => {
    http.get('/api/documents').subscribe();
    expect(controller.expectOne('/api/documents').request.headers.get('Authorization')).toBe('Bearer abc');
  });

  it('does not leak the token to third-party hosts', () => {
    http.get('https://evil.example.com/steal').subscribe();
    expect(controller.expectOne('https://evil.example.com/steal').request.headers.has('Authorization')).toBeFalse();
  });
});
