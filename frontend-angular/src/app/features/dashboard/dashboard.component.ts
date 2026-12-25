import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { ChartConfiguration } from 'chart.js';
import { forkJoin } from 'rxjs';
import { DocumentResponse, MetricsResponse } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { DocumentService } from '../../core/services/document.service';
import { MetricsService } from '../../core/services/metrics.service';
import { ChartComponent } from '../../shared/chart.component';
import { formatNumber } from '../../shared/format';
import { StatCardComponent } from '../../shared/stat-card.component';

/** Landing dashboard: KPIs, 7-day activity and recently uploaded documents. */
@Component({
  selector: 'app-dashboard',
  imports: [StatCardComponent, ChartComponent, MatCardModule, MatIconModule, MatButtonModule, MatListModule, MatProgressBarModule, RouterLink, DatePipe],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Dashboard</h1>
          <p>Welcome back, {{ auth.username() }}. Here is the state of your knowledge base.</p>
        </div>
        <div class="actions">
          @if (auth.isAdmin()) {
            <a mat-stroked-button routerLink="/upload"><mat-icon>cloud_upload</mat-icon>Upload</a>
          }
          <a mat-flat-button routerLink="/chat"><mat-icon>forum</mat-icon>Ask a question</a>
        </div>
      </div>
      @if (loading()) { <mat-progress-bar mode="indeterminate" /> }

      @if (metrics(); as m) {
        <div class="grid">
          <app-stat-card label="Total Documents" [value]="fmt(m.uploadedDocuments)" icon="description" />
          <app-stat-card label="Total Chunks" [value]="fmt(m.totalChunks)" icon="view_module" />
          <app-stat-card label="Total Questions" [value]="fmt(m.questionCount)" icon="question_answer" />
          <app-stat-card label="Avg Response Time" [value]="fmt(m.avgResponseTimeMs) + ' ms'" icon="timer" />
        </div>

        <div class="grid-2 section">
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Questions – last 7 days</mat-card-title></mat-card-header>
            <mat-card-content><app-chart [config]="chart()" [height]="260" /></mat-card-content>
          </mat-card>
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Recent documents</mat-card-title></mat-card-header>
            <mat-card-content>
              @if (recentDocs().length === 0) {
                <p class="muted">No documents yet. Upload PDF, DOCX or TXT files to build the knowledge base.</p>
              }
              <mat-list>
                @for (d of recentDocs(); track d.id) {
                  <mat-list-item>
                    <mat-icon matListItemIcon class="material-icons-outlined">description</mat-icon>
                    <span matListItemTitle>{{ d.documentName }}</span>
                    <span matListItemLine class="muted">{{ d.chunkCount }} chunks · {{ d.uploadDate | date: 'medium' }}</span>
                  </mat-list-item>
                }
              </mat-list>
            </mat-card-content>
          </mat-card>
        </div>
      }
    </div>
  `,
  styles: `
    .actions { display: flex; gap: 8px; }
    .section { margin-top: 16px; }
  `
})
export class DashboardComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly metricsService = inject(MetricsService);
  private readonly documentService = inject(DocumentService);

  protected readonly metrics = signal<MetricsResponse | null>(null);
  protected readonly documents = signal<DocumentResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly fmt = formatNumber;

  protected readonly recentDocs = computed(() => this.documents().slice(0, 5));

  protected readonly chart = computed<ChartConfiguration>(() => {
    const trends = this.metrics()?.trends ?? [];
    return {
      type: 'bar',
      data: {
        labels: trends.map((t) => t.date.slice(5)),
        datasets: [{ label: 'Questions', data: trends.map((t) => t.questions), backgroundColor: '#3d7bd9', borderRadius: 6 }]
      },
      options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } }
    };
  });

  ngOnInit(): void {
    forkJoin({ metrics: this.metricsService.metrics(7), documents: this.documentService.list() }).subscribe({
      next: ({ metrics, documents }) => {
        this.metrics.set(metrics);
        this.documents.set(documents);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }
}
