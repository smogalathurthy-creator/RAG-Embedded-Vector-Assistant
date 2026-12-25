import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, ElementRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatListModule } from '@angular/material/list';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ChatSession, Citation } from '../../core/models/api.models';
import { ChatService } from '../../core/services/chat.service';

/** A rendered chat turn (one user question + assistant answer). */
export interface ChatTurn {
  question: string;
  answer?: string;
  citations: Citation[];
  responseTimeMs?: number;
  totalTokens?: number;
  pending?: boolean;
  failed?: boolean;
  timestamp: Date;
}

const SESSION_KEY = 'rag.chat.session';

/** Multi-turn RAG chat with sessions, conversation history and source citations. */
@Component({
  selector: 'app-chat',
  imports: [
    FormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatListModule,
    MatChipsModule, MatTooltipModule, MatProgressBarModule, DatePipe, DecimalPipe
  ],
  template: `
    <div class="page chat-page">
      <aside class="sessions">
        <button mat-flat-button class="full-width" (click)="newSession()"><mat-icon>add</mat-icon>New conversation</button>
        <h3>History</h3>
        <mat-nav-list>
          @for (s of sessions(); track s.sessionId) {
            <a mat-list-item [activated]="s.sessionId === sessionId()" (click)="openSession(s.sessionId)">
              <span matListItemTitle>{{ s.title }}</span>
              <span matListItemLine class="muted">{{ s.turns }} turns · {{ s.lastActivity | date: 'short' }}</span>
            </a>
          } @empty {
            <p class="muted small">No previous conversations.</p>
          }
        </mat-nav-list>
      </aside>

      <section class="chat">
        <div class="chat-header">
          <div>
            <h1>Chat Assistant</h1>
            <p class="muted">Answers are grounded only in uploaded documents, with citations.</p>
          </div>
          @if (turns().length) {
            <button mat-stroked-button (click)="clearSession()"><mat-icon>delete_sweep</mat-icon>Clear</button>
          }
        </div>

        <div class="messages" #messages>
          @if (!turns().length) {
            <div class="empty">
              <mat-icon class="big">forum</mat-icon>
              <p>Ask anything about your organisation's documents.</p>
              <div class="suggestions">
                @for (s of suggestions; track s) {
                  <button mat-stroked-button (click)="ask(s)">{{ s }}</button>
                }
              </div>
            </div>
          }
          @for (turn of turns(); track $index) {
            <div class="msg user"><div class="bubble">{{ turn.question }}</div></div>
            <div class="msg bot">
              <mat-icon class="avatar">smart_toy</mat-icon>
              <div class="bubble">
                @if (turn.pending) {
                  <span class="typing">Searching knowledge base<span>.</span><span>.</span><span>.</span></span>
                } @else {
                  <div class="answer" [class.failed]="turn.failed">{{ turn.answer }}</div>
                  @if (turn.citations.length) {
                    <div class="citations">
                      <span class="muted small">Sources:</span>
                      <mat-chip-set>
                        @for (c of turn.citations; track $index) {
                          <mat-chip [matTooltip]="c.snippet ?? ''" matTooltipClass="citation-tip">
                            <mat-icon matChipAvatar>description</mat-icon>[{{ $index + 1 }}] {{ c.document }} · p.{{ c.page }}
                          </mat-chip>
                        }
                      </mat-chip-set>
                    </div>
                  }
                  @if (turn.responseTimeMs !== undefined) {
                    <div class="meta">{{ turn.responseTimeMs | number }} ms
                      @if (turn.totalTokens) { · {{ turn.totalTokens | number }} tokens }
                    </div>
                  }
                }
              </div>
            </div>
          }
        </div>

        <form class="composer" (ngSubmit)="ask(question)">
          <mat-form-field appearance="outline" class="input">
            <mat-label>Ask a question</mat-label>
            <textarea matInput [(ngModel)]="question" name="question" rows="2" maxlength="2000"
                      (keydown.enter)="onEnter($event)" [disabled]="sending()"></textarea>
            <mat-hint align="end">{{ question.length }}/2000 · Enter to send, Shift+Enter for newline</mat-hint>
          </mat-form-field>
          <button mat-fab type="submit" aria-label="Send" [disabled]="!question.trim() || sending()">
            <mat-icon>send</mat-icon>
          </button>
        </form>
      </section>
    </div>
  `,
  styles: `
    .chat-page { display: grid; grid-template-columns: 280px 1fr; gap: 24px; height: calc(100vh - 64px); padding-bottom: 8px; }
    @media (max-width: 960px) { .chat-page { grid-template-columns: 1fr; } .sessions { display: none; } }
    .sessions { overflow-y: auto; border-right: 1px solid var(--mat-sys-outline-variant); padding-right: 16px; }
    .sessions h3 { margin: 20px 0 4px; font: var(--mat-sys-title-small); }
    .chat { display: flex; flex-direction: column; min-height: 0; }
    .chat-header { display: flex; justify-content: space-between; align-items: center; }
    .chat-header h1 { margin: 0; font: var(--mat-sys-headline-small); }
    .chat-header p { margin: 4px 0 8px; }
    .messages { flex: 1; overflow-y: auto; padding: 8px 4px; display: flex; flex-direction: column; gap: 12px; }
    .msg { display: flex; gap: 8px; align-items: flex-start; }
    .msg.user { justify-content: flex-end; }
    .bubble { max-width: 80%; padding: 12px 16px; border-radius: 16px; line-height: 1.5; white-space: pre-wrap; }
    .user .bubble { background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); border-bottom-right-radius: 4px; }
    .bot .bubble { background: var(--mat-sys-surface-container); border-bottom-left-radius: 4px; }
    .avatar { color: var(--mat-sys-primary); margin-top: 8px; }
    .failed { color: var(--mat-sys-error); }
    .citations { margin-top: 10px; white-space: normal; }
    .meta { margin-top: 6px; font-size: 11px; color: var(--mat-sys-on-surface-variant); }
    .composer { display: flex; gap: 12px; align-items: flex-start; padding-top: 8px; }
    .input { flex: 1; }
    .empty { text-align: center; margin: auto; color: var(--mat-sys-on-surface-variant); }
    .big { font-size: 56px; width: 56px; height: 56px; }
    .suggestions { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; margin-top: 12px; }
    .small { font-size: 12px; }
    .typing span { animation: blink 1.4s infinite both; }
    .typing span:nth-child(2) { animation-delay: 0.2s; }
    .typing span:nth-child(3) { animation-delay: 0.4s; }
    @keyframes blink { 0%, 80%, 100% { opacity: 0; } 40% { opacity: 1; } }
  `
})
export class ChatComponent implements OnInit {
  private readonly chat = inject(ChatService);
  private readonly messagesEl = viewChild<ElementRef<HTMLDivElement>>('messages');

  protected readonly sessions = signal<ChatSession[]>([]);
  protected readonly sessionId = signal<string>(sessionStorage.getItem(SESSION_KEY) ?? ChatService.newSessionId());
  protected readonly turns = signal<ChatTurn[]>([]);
  protected readonly sending = signal(false);
  protected question = '';

  protected readonly suggestions = [
    'How many PTO days do full-time employees receive?',
    'What is the minimum password length?',
    'What is the hotel nightly limit for business travel?'
  ];

  ngOnInit(): void {
    sessionStorage.setItem(SESSION_KEY, this.sessionId());
    this.loadSessions();
    this.openSession(this.sessionId());
  }

  loadSessions(): void {
    this.chat.sessions().subscribe((s) => this.sessions.set(s));
  }

  openSession(id: string): void {
    this.sessionId.set(id);
    sessionStorage.setItem(SESSION_KEY, id);
    this.chat.history(id).subscribe((items) => {
      this.turns.set(items.map((h) => ({
        question: h.question,
        answer: h.answer,
        citations: h.citations ?? [],
        responseTimeMs: h.responseTimeMs,
        timestamp: new Date(h.timestamp)
      })));
      this.scrollToBottom();
    });
  }

  newSession(): void {
    const id = ChatService.newSessionId();
    this.sessionId.set(id);
    sessionStorage.setItem(SESSION_KEY, id);
    this.turns.set([]);
  }

  clearSession(): void {
    this.chat.clear(this.sessionId()).subscribe(() => {
      this.turns.set([]);
      this.loadSessions();
    });
  }

  onEnter(event: Event): void {
    const keyboard = event as KeyboardEvent;
    if (!keyboard.shiftKey) {
      keyboard.preventDefault();
      this.ask(this.question);
    }
  }

  ask(text: string): void {
    const question = text.trim();
    if (!question || this.sending()) {
      return;
    }
    const turn: ChatTurn = { question, citations: [], pending: true, timestamp: new Date() };
    this.turns.update((t) => [...t, turn]);
    this.question = '';
    this.sending.set(true);
    this.scrollToBottom();

    this.chat.ask(this.sessionId(), question).subscribe({
      next: (res) => {
        Object.assign(turn, {
          pending: false,
          answer: res.answer,
          citations: res.citations ?? [],
          responseTimeMs: res.responseTimeMs,
          totalTokens: res.tokenUsage?.totalTokens
        });
        this.finish(true);
      },
      error: () => {
        Object.assign(turn, { pending: false, failed: true, answer: 'Sorry, the request failed. Please try again.' });
        this.finish(false);
      }
    });
  }

  private finish(success: boolean): void {
    this.turns.update((t) => [...t]);
    this.sending.set(false);
    this.scrollToBottom();
    if (success) {
      this.loadSessions();
    }
  }

  private scrollToBottom(): void {
    setTimeout(() => {
      const el = this.messagesEl()?.nativeElement;
      if (el) {
        el.scrollTop = el.scrollHeight;
      }
    });
  }
}
