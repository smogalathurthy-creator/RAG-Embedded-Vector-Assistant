import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ChartConfiguration } from 'chart.js';
import { EvaluationCase, EvaluationResult, EvaluationSummary } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { EvaluationService } from '../../core/services/evaluation.service';
import { NotificationService } from '../../core/services/notification.service';
import { ChartComponent } from '../../shared/chart.component';
import { percent } from '../../shared/format';
import { StatCardComponent } from '../../shared/stat-card.component';

/** Evaluation dashboard: run the golden dataset, compare runs and inspect per-question metrics. */
@Component({
  selector: 'app-evaluation',
  imports: [
    FormsModule, MatCardModule, MatButtonModule, MatIconModule, MatSlideToggleModule, MatTableModule, MatProgressBarModule,
    MatSelectModule, MatFormFieldModule, MatExpansionModule, MatTooltipModule, ChartComponent, StatCardComponent, DatePipe, DecimalPipe
  ],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Evaluation</h1>
          <p>Faithfulness, relevance, context precision and context recall against a golden dataset ({{ dataset().length }} cases).</p>
        </div>
        @if (auth.isAdmin()) {
          <div class="actions">
            <mat-slide-toggle [(ngModel)]="useLlmJudge" matTooltip="Use the GitHub Copilot model as judge for faithfulness/relevance (extra tokens)">
              LLM-as-judge
            </mat-slide-toggle>
            <button mat-flat-button (click)="run()" [disabled]="running()"><mat-icon>play_arrow</mat-icon>Run evaluation</button>
          </div>
        }
      </div>
      @if (running()) {
        <mat-progress-bar mode="indeterminate" />
        <p class="muted">Running {{ dataset().length }} questions through the RAG pipeline…</p>
      }

      @if (selected(); as s) {
        <div class="grid">
          <app-stat-card label="Faithfulness" [value]="pct(s.avgFaithfulness)" icon="verified" />
          <app-stat-card label="Relevance" [value]="pct(s.avgRelevance)" icon="track_changes" />
          <app-stat-card label="Context Precision" [value]="pct(s.avgContextPrecision)" icon="filter_center_focus" />
          <app-stat-card label="Context Recall" [value]="pct(s.avgContextRecall)" icon="all_inclusive" />
        </div>
      }

      <div class="grid-2 section">
        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>Run history</mat-card-title></mat-card-header>
          <mat-card-content>
            @if (runs().length) { <app-chart [config]="runsChart()" [height]="260" /> }
            @else { <p class="muted">No evaluation runs yet.</p> }
          </mat-card-content>
        </mat-card>
        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>Selected run</mat-card-title></mat-card-header>
          <mat-card-content>
            <mat-form-field appearance="outline" class="full-width">
              <mat-label>Run</mat-label>
              <mat-select [ngModel]="selected()?.runId" (ngModelChange)="selectRun($event)">
                @for (r of runs(); track r.runId) {
                  <mat-option [value]="r.runId">{{ r.completedAt | date: 'medium' }} · {{ pct(r.overallScore) }} overall</mat-option>
                }
              </mat-select>
            </mat-form-field>
            @if (selected(); as s) {
              <p>Cases: <strong>{{ s.totalCases }}</strong> · Overall: <strong>{{ pct(s.overallScore) }}</strong> ·
                Avg latency: <strong>{{ s.avgLatencyMs | number }} ms</strong></p>
              <app-chart [config]="radarChart()" [height]="200" />
            }
          </mat-card-content>
        </mat-card>
      </div>

      @if (results().length) {
        <mat-card appearance="outlined" class="section">
          <mat-card-header><mat-card-title>Per-question results</mat-card-title></mat-card-header>
          <mat-card-content>
            <mat-accordion multi>
              @for (r of results(); track r.id) {
                <mat-expansion-panel>
                  <mat-expansion-panel-header>
                    <mat-panel-title>{{ r.testQuestion }}</mat-panel-title>
                    <mat-panel-description class="scores">
                      <span class="score-pill" matTooltip="Faithfulness">F {{ pct(r.faithfulnessScore) }}</span>
                      <span class="score-pill" matTooltip="Relevance">R {{ pct(r.relevanceScore) }}</span>
                      <span class="score-pill" matTooltip="Context precision">CP {{ pct(r.contextPrecision) }}</span>
                      <span class="score-pill" matTooltip="Context recall">CR {{ pct(r.contextRecall) }}</span>
                    </mat-panel-description>
                  </mat-expansion-panel-header>
                  <div class="detail">
                    <div><h4>Expected</h4><p>{{ r.expectedAnswer }}</p></div>
                    <div><h4>Generated</h4><p>{{ r.generatedAnswer }}</p></div>
                  </div>
                  <p class="muted small">Sources: {{ r.retrievedSources.join(', ') || 'none' }} · {{ r.latencyMs }} ms · judge: {{ r.judge }}</p>
                </mat-expansion-panel>
              }
            </mat-accordion>
          </mat-card-content>
        </mat-card>
      }

      @if (dataset().length) {
        <mat-card appearance="outlined" class="section">
          <mat-card-header><mat-card-title>Golden dataset</mat-card-title></mat-card-header>
          <mat-card-content class="table-wrapper">
            <table mat-table [dataSource]="dataset()">
              <ng-container matColumnDef="id"><th mat-header-cell *matHeaderCellDef>ID</th><td mat-cell *matCellDef="let c">{{ c.id }}</td></ng-container>
              <ng-container matColumnDef="question"><th mat-header-cell *matHeaderCellDef>Question</th><td mat-cell *matCellDef="let c">{{ c.question }}</td></ng-container>
              <ng-container matColumnDef="expectedAnswer"><th mat-header-cell *matHeaderCellDef>Expected answer</th><td mat-cell *matCellDef="let c">{{ c.expectedAnswer }}</td></ng-container>
              <tr mat-header-row *matHeaderRowDef="datasetColumns"></tr>
              <tr mat-row *matRowDef="let row; columns: datasetColumns"></tr>
            </table>
          </mat-card-content>
        </mat-card>
      }
    </div>
  `,
  styles: `
    .actions { display: flex; align-items: center; gap: 16px; }
    .section { margin-top: 16px; }
    .scores { justify-content: flex-end; gap: 6px; flex-wrap: wrap; }
    .detail { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
    @media (max-width: 700px) { .detail { grid-template-columns: 1fr; } .scores { display: none; } }
    h4 { margin: 8px 0 4px; }
    .small { font-size: 12px; }
    table { width: 100%; }
  `
})
export class EvaluationComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly evaluation = inject(EvaluationService);
  private readonly notify = inject(NotificationService);

  protected readonly runs = signal<EvaluationSummary[]>([]);
  protected readonly selected = signal<EvaluationSummary | null>(null);
  protected readonly results = signal<EvaluationResult[]>([]);
  protected readonly dataset = signal<EvaluationCase[]>([]);
  protected readonly running = signal(false);
  protected useLlmJudge = false;
  protected readonly pct = percent;
  protected readonly datasetColumns = ['id', 'question', 'expectedAnswer'];

  protected readonly runsChart = computed<ChartConfiguration>(() => {
    const runs = [...this.runs()].reverse();
    const labels = runs.map((r) => new Date(r.completedAt).toLocaleString());
    const series = (label: string, color: string, pick: (r: EvaluationSummary) => number) =>
      ({ label, data: runs.map(pick), borderColor: color, backgroundColor: color, tension: 0.3 });
    return {
      type: 'line',
      data: {
        labels,
        datasets: [
          series('Faithfulness', '#3d7bd9', (r) => r.avgFaithfulness),
          series('Relevance', '#10b981', (r) => r.avgRelevance),
          series('Context precision', '#f59e0b', (r) => r.avgContextPrecision),
          series('Context recall', '#8b5cf6', (r) => r.avgContextRecall)
        ]
      },
      options: { scales: { y: { min: 0, max: 1 } }, plugins: { legend: { position: 'bottom' } } }
    };
  });

  protected readonly radarChart = computed<ChartConfiguration>(() => {
    const s = this.selected();
    return {
      type: 'radar',
      data: {
        labels: ['Faithfulness', 'Relevance', 'Context precision', 'Context recall'],
        datasets: [{
          label: 'Score',
          data: s ? [s.avgFaithfulness, s.avgRelevance, s.avgContextPrecision, s.avgContextRecall] : [],
          backgroundColor: 'rgba(61,123,217,0.25)', borderColor: '#3d7bd9'
        }]
      },
      options: { scales: { r: { min: 0, max: 1, ticks: { stepSize: 0.25 } } }, plugins: { legend: { display: false } } }
    };
  });

  ngOnInit(): void {
    this.evaluation.dataset().subscribe((d) => this.dataset.set(d));
    this.loadRuns();
  }

  loadRuns(selectRunId?: string): void {
    this.evaluation.runs().subscribe((runs) => {
      this.runs.set(runs);
      const target = runs.find((r) => r.runId === selectRunId) ?? runs[0];
      if (target) {
        this.selectRun(target.runId);
      }
    });
  }

  selectRun(runId: string): void {
    this.selected.set(this.runs().find((r) => r.runId === runId) ?? null);
    this.evaluation.results(runId).subscribe((r) => this.results.set(r));
  }

  run(): void {
    this.running.set(true);
    this.evaluation.run({ useLlmJudge: this.useLlmJudge }).subscribe({
      next: (summary) => {
        this.running.set(false);
        this.notify.success(`Evaluation complete: ${percent(summary.overallScore)} overall`);
        this.loadRuns(summary.runId);
      },
      error: () => this.running.set(false)
    });
  }
}
