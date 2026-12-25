import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { EvaluationCase, EvaluationResult, EvaluationRunRequest, EvaluationSummary } from '../models/api.models';
import { AppConfigService } from './app-config.service';

/** Evaluation framework API client. */
@Injectable({ providedIn: 'root' })
export class EvaluationService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);

  run(request: EvaluationRunRequest = {}): Observable<EvaluationSummary> {
    return this.http.post<EvaluationSummary>(this.config.url('/api/evaluation/run'), request);
  }

  results(runId?: string, limit = 200): Observable<EvaluationResult[]> {
    let params = new HttpParams().set('limit', limit);
    if (runId) {
      params = params.set('runId', runId);
    }
    return this.http.get<EvaluationResult[]>(this.config.url('/api/evaluation/results'), { params });
  }

  runs(limit = 20): Observable<EvaluationSummary[]> {
    return this.http.get<EvaluationSummary[]>(this.config.url('/api/evaluation/runs'), {
      params: new HttpParams().set('limit', limit)
    });
  }

  dataset(): Observable<EvaluationCase[]> {
    return this.http.get<EvaluationCase[]>(this.config.url('/api/evaluation/dataset'));
  }
}
