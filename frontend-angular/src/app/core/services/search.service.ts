import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SearchRequest, SearchResponse } from '../models/api.models';
import { AppConfigService } from './app-config.service';

/** Retrieval API client (vector, keyword and hybrid search). */
@Injectable({ providedIn: 'root' })
export class SearchService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);

  search(request: SearchRequest): Observable<SearchResponse> {
    return this.http.post<SearchResponse>(this.config.url('/api/search'), request);
  }
}
