import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { MetricsResponse, UsageTrendPoint } from '../models/api.models';
import { AppConfigService } from './app-config.service';

/** Usage metrics API client. */
@Injectable({ providedIn: 'root' })
export class MetricsService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);

  metrics(days = 14): Observable<MetricsResponse> {
    return this.http.get<MetricsResponse>(this.config.url('/api/metrics'), { params: new HttpParams().set('days', days) });
  }

  trends(days = 14): Observable<UsageTrendPoint[]> {
    return this.http.get<UsageTrendPoint[]>(this.config.url('/api/metrics/trends'), {
      params: new HttpParams().set('days', days)
    });
  }

  health(): Observable<{ status: string }> {
    return this.http.get<{ status: string }>(this.config.url('/actuator/health'));
  }
}
