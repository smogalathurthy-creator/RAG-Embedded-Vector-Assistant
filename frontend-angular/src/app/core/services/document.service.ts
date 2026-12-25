import { HttpClient, HttpEvent } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DocumentResponse } from '../models/api.models';
import { AppConfigService } from './app-config.service';

/** Document ingestion and library API client. */
@Injectable({ providedIn: 'root' })
export class DocumentService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);

  static readonly ACCEPTED_EXTENSIONS = ['.pdf', '.docx', '.txt'];

  list(): Observable<DocumentResponse[]> {
    return this.http.get<DocumentResponse[]>(this.config.url('/api/documents'));
  }

  get(id: string): Observable<DocumentResponse> {
    return this.http.get<DocumentResponse>(this.config.url(`/api/documents/${encodeURIComponent(id)}`));
  }

  /** Uploads with progress events so the UI can render a progress bar. */
  upload(file: File): Observable<HttpEvent<DocumentResponse>> {
    const form = new FormData();
    form.append('file', file, file.name);
    return this.http.post<DocumentResponse>(this.config.url('/api/documents/upload'), form, {
      reportProgress: true,
      observe: 'events'
    });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(this.config.url(`/api/documents/${encodeURIComponent(id)}`));
  }

  static isAccepted(file: File): boolean {
    const name = file.name.toLowerCase();
    return DocumentService.ACCEPTED_EXTENSIONS.some((ext) => name.endsWith(ext));
  }
}
