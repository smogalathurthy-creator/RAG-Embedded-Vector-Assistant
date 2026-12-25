import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { ChartConfiguration } from 'chart.js';
import { Subscription, interval, startWith, switchMap } from 'rxjs';
import { MetricsResponse } from '../../core/models/api.models';
import { MetricsService } from '../../core/services/metrics.service';
import { ChartComponent } from '../../shared/chart.component';
import { formatNumber } from '../../shared/format';
import { StatCardComponent } from '../../shared/stat-card.component';

/** Operational monitoring: usage trends, latency and token consumption with optional auto-refresh. */
@Component({
  selector: 'app-monitoring',
  imports: [FormsModule, MatCardModule, MatButtonModule, MatButtonToggleModule, MatIconModule, MatSlideToggleModule, MatProgressBarModule, ChartComponent, StatCardComponent],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Monitoring</h1>
          <p>Usage trends, latency and GitHub Copilot token consumption. Backend health: <strong>{{ health() }}</strong></p>
        </div>
        <div class="actions">
          <mat-button-toggle-group [ngModel]="days()" (ngModelChange)="setDays($event)" aria-label="Time range">
            <mat-button-toggle [value]="7">7d</mat-button-toggle>
            <mat-button-toggle [value]="14">14d</mat-button-toggle>
            <mat-button-toggle [value]="30">30d</mat-button-toggle>
          </mat-button-toggle-group>
          <mat-slide-toggle [ngModel]="autoRefresh()" (ngModelChange)="setAutoRefresh($event)">Auto-refresh</mat-slide-toggle>
        </div>
      </div>
      @if (loading()) { <mat-progress-bar mode="indeterminate" /> }

      @if (metrics(); as m) {
        <div class="grid">
          <app-stat-card label="Questions" [value]="fmt(m.questionCount)" icon="question_answer" />
          <app-stat-card label="Documents" [value]="fmt(m.uploadedDocuments)" icon="description" [hint]="fmt(m.totalChunks) + ' chunks'" />
          <app-stat-card label="Avg Response" [value]="fmt(m.avgResponseTimeMs) + ' ms'" icon="timer" />
          <app-stat-card label="Total Tokens" [value]="fmt(m.tokenUsage.totalTokens)" icon="token"
                         [hint]="fmt(m.tokenUsage.inputTokens) + ' in / ' + fmt(m.tokenUsage.outputTokens) + ' out'" />
          <app-stat-card label="Embedding Requests" [value]="fmt(m.embeddingRequests)" icon="scatter_plot" />
          <app-stat-card label="Chat Completions" [value]="fmt(m.chatCompletions)" icon="smart_toy" />
        </div>

        <div class="grid-2 section">
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Usage trends</mat-card-title></mat-card-header>
            <mat-card-content><app-chart [config]="usageChart()" /></mat-card-content>
          </mat-card>
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Token consumption</mat-card-title></mat-card-header>
            <mat-card-content><app-chart [config]="tokenChart()" /></mat-card-content>
          </mat-card>
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Average response time (ms)</mat-card-title></mat-card-header>
            <mat-card-content><app-chart [config]="latencyChart()" /></mat-card-content>
          </mat-card>
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Token split</mat-card-title></mat-card-header>
            <mat-card-content><app-chart [config]="splitChart()" /></mat-card-content>
          </mat-card>
        </div>
      }
    </div>
  `,
  styles: `
    .actions { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; }
    .section { margin-top: 16px; }
  `
})
export class MonitoringComponent implements OnInit, OnDestroy {
  private readonly metricsService = inject(MetricsService);

  protected readonly metrics = signal<MetricsResponse | null>(null);
  protected readonly days = signal(14);
  protected readonly autoRefresh = signal(false);
  protected readonly loading = signal(false);
  protected readonly health = signal('UNKNOWN');
  protected readonly fmt = formatNumber;
  private refreshSub?: Subscription;

  private readonly labels = computed(() => (this.metrics()?.trends ?? []).map((t) => t.date.slice(5)));

  protected readonly usageChart = computed<ChartConfiguration>(() => {
    const t = this.metrics()?.trends ?? [];
    return {
      type: 'line',
      data: {
        labels: this.labels(),
        datasets: [
          { label: 'Questions', data: t.map((p) => p.questions), borderColor: '#3d7bd9', backgroundColor: 'rgba(61,123,217,0.15)', fill: true, tension: 0.3 },
          { label: 'Embedding requests', data: t.map((p) => p.embeddingRequests), borderColor: '#10b981', backgroundColor: 'rgba(16,185,129,0.15)', fill: true, tension: 0.3 }
        ]
      },
      options: { scales: { y: { beginAtZero: true, ticks: { precision: 0 } } }, plugins: { legend: { position: 'bottom' } } }
    };
  });

  protected readonly tokenChart = computed<ChartConfiguration>(() => {
    const t = this.metrics()?.trends ?? [];
    return {
      type: 'bar',
      data: {
        labels: this.labels(),
        datasets: [
          { label: 'Chat tokens', data: t.map((p) => p.chatTokens), backgroundColor: '#3d7bd9', stack: 'tokens' },
          { label: 'Embedding tokens', data: t.map((p) => p.embeddingTokens), backgroundColor: '#f59e0b', stack: 'tokens' }
        ]
      },
      options: { scales: { x: { stacked: true }, y: { stacked: true, beginAtZero: true } }, plugins: { legend: { position: 'bottom' } } }
    };
  });

  protected readonly latencyChart = computed<ChartConfiguration>(() => {
    const t = this.metrics()?.trends ?? [];
    return {
      type: 'line',
      data: {
        labels: this.labels(),
        datasets: [{ label: 'Avg response time', data: t.map((p) => p.avgResponseTimeMs), borderColor: '#8b5cf6', tension: 0.3 }]
      },
      options: { scales: { y: { beginAtZero: true } }, plugins: { legend: { display: false } } }
    };
  });

  protected readonly splitChart = computed<ChartConfiguration>(() => {
    const t = this.metrics()?.trends ?? [];
    const chat = t.reduce((sum, p) => sum + p.chatTokens, 0);
    const embed = t.reduce((sum, p) => sum + p.embeddingTokens, 0);
    return {
      type: 'doughnut',
      data: { labels: ['Chat (Copilot)', 'Embeddings'], datasets: [{ data: [chat, embed], backgroundColor: ['#3d7bd9', '#f59e0b'] }] },
      options: { plugins: { legend: { position: 'bottom' } } }
    };
  });

  ngOnInit(): void {
    this.load();
  }

  ngOnDestroy(): void {
    this.refreshSub?.unsubscribe();
  }

  setDays(days: number): void {
    this.days.set(days);
    this.load();
  }

  setAutoRefresh(enabled: boolean): void {
    this.autoRefresh.set(enabled);
    this.refreshSub?.unsubscribe();
    if (enabled) {
      this.refreshSub = interval(30_000).pipe(startWith(0), switchMap(() => this.metricsService.metrics(this.days())))
        .subscribe((m) => this.metrics.set(m));
    }
  }

  load(): void {
    this.loading.set(true);
    this.metricsService.metrics(this.days()).subscribe({
      next: (m) => {
        this.metrics.set(m);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
    this.metricsService.health().subscribe({
      next: (h) => this.health.set(h.status),
      error: () => this.health.set('DOWN')
    });
  }
}
