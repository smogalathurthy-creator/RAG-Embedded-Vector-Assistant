import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { SearchMode, SearchResponse } from '../../core/models/api.models';
import { SearchService } from '../../core/services/search.service';

/** Retrieval playground comparing vector, keyword and hybrid (0.7·vector + 0.3·keyword) search. */
@Component({
  selector: 'app-search',
  imports: [
    ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    MatButtonToggleModule, MatIconModule, MatProgressBarModule, MatTooltipModule, DecimalPipe
  ],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Search</h1>
          <p>Inspect raw retrieval results and similarity scores without invoking the LLM.</p>
        </div>
      </div>

      <mat-card appearance="outlined">
        <mat-card-content>
          <form [formGroup]="form" (ngSubmit)="search()" class="form">
            <mat-form-field appearance="outline" class="query">
              <mat-label>Search query</mat-label>
              <mat-icon matPrefix>search</mat-icon>
              <input matInput formControlName="query" placeholder="e.g. How many PTO days do employees get?" />
            </mat-form-field>
            <mat-form-field appearance="outline" class="topk">
              <mat-label>Top K</mat-label>
              <mat-select formControlName="topK">
                @for (k of [3, 5, 10, 20]; track k) { <mat-option [value]="k">{{ k }}</mat-option> }
              </mat-select>
            </mat-form-field>
            <mat-button-toggle-group formControlName="mode" aria-label="Search mode">
              <mat-button-toggle value="HYBRID" matTooltip="0.7 × vector + 0.3 × keyword">Hybrid</mat-button-toggle>
              <mat-button-toggle value="VECTOR" matTooltip="Atlas $vectorSearch (cosine)">Vector</mat-button-toggle>
              <mat-button-toggle value="KEYWORD" matTooltip="Atlas $search (BM25)">Keyword</mat-button-toggle>
            </mat-button-toggle-group>
            <button mat-flat-button type="submit" [disabled]="form.invalid || loading()">Search</button>
          </form>
        </mat-card-content>
        @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
      </mat-card>

      @if (result(); as r) {
        <p class="muted summary">{{ r.retrievedChunks.length }} results · mode {{ r.mode }} · {{ r.latencyMs }} ms</p>
        @for (chunk of r.retrievedChunks; track chunk.chunkId; let i = $index) {
          <mat-card appearance="outlined" class="result">
            <mat-card-header>
              <mat-card-title>#{{ i + 1 }} · {{ chunk.sourceDocument }}</mat-card-title>
              <mat-card-subtitle>Page {{ chunk.pageNumber }}</mat-card-subtitle>
              <span class="spacer"></span>
              <span class="score-pill" matTooltip="Final ranking score">{{ chunk.score | number: '1.3-3' }}</span>
            </mat-card-header>
            <mat-card-content>
              <div class="bars">
                <div class="bar-row">
                  <span>Vector</span>
                  <div class="bar"><div class="fill vector" [style.width.%]="chunk.vectorScore * 100"></div></div>
                  <span class="mono">{{ chunk.vectorScore | number: '1.3-3' }}</span>
                </div>
                <div class="bar-row">
                  <span>Keyword</span>
                  <div class="bar"><div class="fill keyword" [style.width.%]="chunk.keywordScore * 100"></div></div>
                  <span class="mono">{{ chunk.keywordScore | number: '1.3-3' }}</span>
                </div>
              </div>
              <p class="text">{{ chunk.chunkText }}</p>
            </mat-card-content>
          </mat-card>
        } @empty {
          <p class="muted">No matching chunks. Upload documents or try another query.</p>
        }
      }
    </div>
  `,
  styles: `
    .form { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; }
    .query { flex: 1 1 360px; }
    .topk { width: 100px; }
    mat-form-field { margin-bottom: -1.25em; }
    .summary { margin: 16px 0 8px; }
    .result { margin-bottom: 12px; }
    mat-card-header { align-items: center; }
    .bars { display: grid; gap: 4px; margin: 8px 0; max-width: 480px; }
    .bar-row { display: grid; grid-template-columns: 64px 1fr 48px; align-items: center; gap: 8px; font-size: 12px; }
    .bar { height: 6px; border-radius: 3px; background: var(--mat-sys-surface-container-high); overflow: hidden; }
    .fill { height: 100%; }
    .fill.vector { background: #3d7bd9; }
    .fill.keyword { background: #f59e0b; }
    .text { white-space: pre-wrap; line-height: 1.5; }
  `
})
export class SearchComponent {
  private readonly searchService = inject(SearchService);

  protected readonly loading = signal(false);
  protected readonly result = signal<SearchResponse | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    query: ['', [Validators.required, Validators.maxLength(2000)]],
    topK: [5],
    mode: ['HYBRID' as SearchMode]
  });

  search(): void {
    if (this.form.invalid) {
      return;
    }
    this.loading.set(true);
    this.searchService.search(this.form.getRawValue()).subscribe({
      next: (res) => {
        this.result.set(res);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }
}
