import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AppConfigService } from './app-config.service';

describe('AppConfigService', () => {
  let service: AppConfigService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.removeItem('rag.apiBaseUrl');
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(AppConfigService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => localStorage.removeItem('rag.apiBaseUrl'));

  it('loads apiBaseUrl from config.json and normalizes trailing slashes', async () => {
    const loading = service.load();
    http.expectOne('config.json').flush({ apiBaseUrl: 'https://api.example.com/' });
    await loading;
    expect(service.url('/api/documents')).toBe('https://api.example.com/api/documents');
  });

  it('falls back to default when config.json is missing', async () => {
    const loading = service.load();
    http.expectOne('config.json').flush('', { status: 404, statusText: 'Not Found' });
    await loading;
    expect(service.url('api/chat')).toBe('/api/chat');
  });

  it('prefers the user override', () => {
    service.setOverride('http://localhost:9090///');
    expect(service.apiBaseUrl).toBe('http://localhost:9090');
    service.setOverride(null);
    expect(service.apiBaseUrl).toBe('');
  });
});
