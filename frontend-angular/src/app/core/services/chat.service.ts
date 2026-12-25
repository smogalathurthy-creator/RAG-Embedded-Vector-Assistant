import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ChatHistoryItem, ChatResponse, ChatSession } from '../models/api.models';
import { AppConfigService } from './app-config.service';

/** RAG chat API client with session/history management. */
@Injectable({ providedIn: 'root' })
export class ChatService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);

  ask(sessionId: string, question: string): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(this.config.url('/api/chat'), { sessionId, question });
  }

  sessions(): Observable<ChatSession[]> {
    return this.http.get<ChatSession[]>(this.config.url('/api/chat/sessions'));
  }

  history(sessionId: string): Observable<ChatHistoryItem[]> {
    return this.http.get<ChatHistoryItem[]>(this.config.url(`/api/chat/history/${encodeURIComponent(sessionId)}`));
  }

  clear(sessionId: string): Observable<void> {
    return this.http.delete<void>(this.config.url(`/api/chat/history/${encodeURIComponent(sessionId)}`));
  }

  /** Session ids must match the backend pattern [A-Za-z0-9_-]{1,64}. */
  static newSessionId(): string {
    return crypto.randomUUID();
  }
}
