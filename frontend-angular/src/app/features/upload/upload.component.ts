import { HttpErrorResponse, HttpEventType } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { DocumentResponse } from '../../core/models/api.models';
import { DocumentService } from '../../core/services/document.service';
import { toErrorMessage } from '../../core/services/error-message';
import { NotificationService } from '../../core/services/notification.service';
import { formatBytes } from '../../shared/format';

type UploadState = 'queued' | 'uploading' | 'processing' | 'done' | 'error';

interface UploadItem {
  file: File;
  progress: number;
  state: UploadState;
  message?: string;
  result?: DocumentResponse;
}

const MAX_FILE_BYTES = 20 * 1024 * 1024;

/** Drag-and-drop upload with per-file progress. Upload progress covers transfer; then the server extracts, chunks and embeds. */
@Component({
  selector: 'app-upload',
  imports: [MatCardModule, MatIconModule, MatButtonModule, MatProgressBarModule, MatListModule, RouterLink],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Upload Documents</h1>
          <p>PDF, DOCX and TXT up to 20 MB. Files are extracted, chunked (500 / 100 overlap), embedded and indexed.</p>
        </div>
        <a mat-stroked-button routerLink="/documents"><mat-icon>folder</mat-icon>Library</a>
      </div>

      <mat-card appearance="outlined">
        <mat-card-content>
          <div class="dropzone" [class.dragging]="dragging()" (dragover)="onDragOver($event)" (dragleave)="dragging.set(false)"
               (drop)="onDrop($event)" (click)="picker.click()" (keydown.enter)="picker.click()" tabindex="0" role="button"
               aria-label="Drop files here or click to browse">
            <mat-icon class="big">cloud_upload</mat-icon>
            <p><strong>Drag & drop files here</strong> or click to browse</p>
            <p class="muted">Accepted: {{ accepted.join(', ') }}</p>
            <input #picker type="file" hidden multiple [accept]="accepted.join(',')" (change)="onPick($event)" />
          </div>

          @if (items().length) {
            <div class="toolbar">
              <span class="muted">{{ items().length }} file(s)</span>
              <span class="spacer"></span>
              <button mat-button (click)="clearFinished()" [disabled]="busy()">Clear finished</button>
              <button mat-flat-button (click)="uploadAll()" [disabled]="busy() || !hasQueued()">
                <mat-icon>upload</mat-icon>Upload all
              </button>
            </div>
            <mat-list>
              @for (item of items(); track item) {
                <mat-list-item class="item">
                  <mat-icon matListItemIcon [class]="'state-' + item.state">{{ stateIcon(item.state) }}</mat-icon>
                  <span matListItemTitle>{{ item.file.name }} <span class="muted">({{ bytes(item.file.size) }})</span></span>
                  <span matListItemLine>
                    @switch (item.state) {
                      @case ('uploading') { Uploading… {{ item.progress }}% }
                      @case ('processing') { Extracting text and generating embeddings… }
                      @case ('done') { Indexed {{ item.result?.chunkCount }} chunks from {{ item.result?.pageCount }} page(s) }
                      @case ('error') { <span class="err">{{ item.message }}</span> }
                      @default { Ready to upload }
                    }
                  </span>
                </mat-list-item>
                @if (item.state === 'uploading' || item.state === 'processing') {
                  <mat-progress-bar [mode]="item.state === 'processing' ? 'indeterminate' : 'determinate'" [value]="item.progress" />
                }
              }
            </mat-list>
          }
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .dropzone {
      border: 2px dashed var(--mat-sys-outline); border-radius: 16px; padding: 48px 16px; text-align: center; cursor: pointer;
      transition: background 0.2s, border-color 0.2s; outline: none;
    }
    .dropzone:hover, .dropzone:focus, .dropzone.dragging { background: var(--mat-sys-primary-container); border-color: var(--mat-sys-primary); }
    .big { font-size: 56px; width: 56px; height: 56px; color: var(--mat-sys-primary); }
    .toolbar { display: flex; align-items: center; gap: 8px; margin-top: 16px; }
    .state-done { color: #2e7d32; }
    .state-error, .err { color: var(--mat-sys-error); }
  `
})
export class UploadComponent {
  private readonly documents = inject(DocumentService);
  private readonly notify = inject(NotificationService);

  protected readonly accepted = DocumentService.ACCEPTED_EXTENSIONS;
  protected readonly items = signal<UploadItem[]>([]);
  protected readonly dragging = signal(false);
  protected readonly busy = signal(false);
  protected readonly bytes = formatBytes;

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(true);
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(false);
    this.addFiles(Array.from(event.dataTransfer?.files ?? []));
  }

  onPick(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.addFiles(Array.from(input.files ?? []));
    input.value = '';
  }

  /** Client-side validation mirrors the backend (which re-validates extension, size and magic bytes). */
  addFiles(files: File[]): void {
    const added: UploadItem[] = files.map((file) => {
      if (!DocumentService.isAccepted(file)) {
        return { file, progress: 0, state: 'error', message: 'Unsupported file type' };
      }
      if (file.size > MAX_FILE_BYTES) {
        return { file, progress: 0, state: 'error', message: 'File exceeds 20 MB limit' };
      }
      if (file.size === 0) {
        return { file, progress: 0, state: 'error', message: 'File is empty' };
      }
      return { file, progress: 0, state: 'queued' };
    });
    this.items.update((list) => [...list, ...added]);
  }

  hasQueued(): boolean {
    return this.items().some((i) => i.state === 'queued');
  }

  clearFinished(): void {
    this.items.update((list) => list.filter((i) => i.state === 'queued' || i.state === 'uploading' || i.state === 'processing'));
  }

  /** Uploads queued files sequentially to keep embedding load predictable. */
  async uploadAll(): Promise<void> {
    this.busy.set(true);
    for (const item of this.items().filter((i) => i.state === 'queued')) {
      await this.uploadOne(item);
    }
    this.busy.set(false);
  }

  private uploadOne(item: UploadItem): Promise<void> {
    return new Promise((resolve) => {
      this.patch(item, { state: 'uploading', progress: 0 });
      this.documents.upload(item.file).subscribe({
        next: (event) => {
          if (event.type === HttpEventType.UploadProgress) {
            const progress = event.total ? Math.round((100 * event.loaded) / event.total) : 0;
            this.patch(item, progress >= 100 ? { state: 'processing', progress } : { progress });
          } else if (event.type === HttpEventType.Response && event.body) {
            this.patch(item, { state: 'done', progress: 100, result: event.body });
            this.notify.success(`${item.file.name} uploaded and indexed`);
          }
        },
        error: (err: HttpErrorResponse) => {
          this.patch(item, { state: 'error', message: toErrorMessage(err) });
          resolve();
        },
        complete: () => resolve()
      });
    });
  }

  private patch(item: UploadItem, changes: Partial<UploadItem>): void {
    Object.assign(item, changes);
    this.items.update((list) => [...list]);
  }

  stateIcon(state: UploadState): string {
    return { queued: 'schedule', uploading: 'upload', processing: 'memory', done: 'check_circle', error: 'error' }[state];
  }
}
