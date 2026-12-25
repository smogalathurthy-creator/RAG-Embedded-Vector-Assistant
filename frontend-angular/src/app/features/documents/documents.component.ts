import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, OnInit, inject, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { filter, switchMap } from 'rxjs';
import { DocumentResponse } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { DocumentService } from '../../core/services/document.service';
import { NotificationService } from '../../core/services/notification.service';
import { ConfirmDialogComponent, ConfirmDialogData } from '../../shared/confirm-dialog.component';
import { formatBytes } from '../../shared/format';

/** Document library with filtering, sorting, paging and admin delete. */
@Component({
  selector: 'app-documents',
  imports: [
    MatTableModule, MatPaginatorModule, MatSortModule, MatFormFieldModule, MatInputModule, MatIconModule,
    MatButtonModule, MatTooltipModule, MatCardModule, MatProgressBarModule, RouterLink, DatePipe
  ],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Document Library</h1>
          <p>{{ dataSource.data.length }} documents indexed for retrieval.</p>
        </div>
        <div class="actions">
          <button mat-stroked-button (click)="load()"><mat-icon>refresh</mat-icon>Refresh</button>
          @if (auth.isAdmin()) {
            <a mat-flat-button routerLink="/upload"><mat-icon>cloud_upload</mat-icon>Upload</a>
          }
        </div>
      </div>

      <mat-card appearance="outlined">
        @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
        <mat-card-content>
          <mat-form-field appearance="outline" class="full-width">
            <mat-label>Filter documents</mat-label>
            <mat-icon matPrefix>search</mat-icon>
            <input matInput (input)="applyFilter($event)" placeholder="Name, uploader, status..." />
          </mat-form-field>

          <div class="table-wrapper">
            <table mat-table [dataSource]="dataSource" matSort matSortActive="uploadDate" matSortDirection="desc">
              <ng-container matColumnDef="documentName">
                <th mat-header-cell *matHeaderCellDef mat-sort-header>Name</th>
                <td mat-cell *matCellDef="let d">
                  <div class="name"><mat-icon class="material-icons-outlined">{{ icon(d) }}</mat-icon>{{ d.documentName }}</div>
                </td>
              </ng-container>
              <ng-container matColumnDef="status">
                <th mat-header-cell *matHeaderCellDef mat-sort-header>Status</th>
                <td mat-cell *matCellDef="let d">
                  <span [class]="'status-' + d.status" [matTooltip]="d.errorMessage ?? ''">{{ d.status }}</span>
                </td>
              </ng-container>
              <ng-container matColumnDef="pageCount">
                <th mat-header-cell *matHeaderCellDef mat-sort-header>Pages</th>
                <td mat-cell *matCellDef="let d">{{ d.pageCount }}</td>
              </ng-container>
              <ng-container matColumnDef="chunkCount">
                <th mat-header-cell *matHeaderCellDef mat-sort-header>Chunks</th>
                <td mat-cell *matCellDef="let d">{{ d.chunkCount }}</td>
              </ng-container>
              <ng-container matColumnDef="sizeBytes">
                <th mat-header-cell *matHeaderCellDef mat-sort-header>Size</th>
                <td mat-cell *matCellDef="let d">{{ bytes(d.sizeBytes) }}</td>
              </ng-container>
              <ng-container matColumnDef="uploadedBy">
                <th mat-header-cell *matHeaderCellDef mat-sort-header>Uploaded by</th>
                <td mat-cell *matCellDef="let d">{{ d.uploadedBy }}</td>
              </ng-container>
              <ng-container matColumnDef="uploadDate">
                <th mat-header-cell *matHeaderCellDef mat-sort-header>Uploaded</th>
                <td mat-cell *matCellDef="let d">{{ d.uploadDate | date: 'medium' }}</td>
              </ng-container>
              <ng-container matColumnDef="actions">
                <th mat-header-cell *matHeaderCellDef></th>
                <td mat-cell *matCellDef="let d">
                  @if (auth.isAdmin()) {
                    <button mat-icon-button matTooltip="Delete document and its vectors" (click)="remove(d)" aria-label="Delete">
                      <mat-icon>delete</mat-icon>
                    </button>
                  }
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="columns"></tr>
              <tr mat-row *matRowDef="let row; columns: columns"></tr>
              <tr class="mat-row" *matNoDataRow>
                <td class="mat-cell empty" [attr.colspan]="columns.length">No documents found.</td>
              </tr>
            </table>
          </div>
          <mat-paginator [pageSizeOptions]="[10, 25, 50]" showFirstLastButtons />
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .actions { display: flex; gap: 8px; }
    .name { display: flex; align-items: center; gap: 8px; font-weight: 500; }
    .empty { padding: 24px; text-align: center; color: var(--mat-sys-on-surface-variant); }
    table { width: 100%; }
  `
})
export class DocumentsComponent implements OnInit, AfterViewInit {
  protected readonly auth = inject(AuthService);
  private readonly documents = inject(DocumentService);
  private readonly notify = inject(NotificationService);
  private readonly dialog = inject(MatDialog);

  private readonly paginator = viewChild.required(MatPaginator);
  private readonly sort = viewChild.required(MatSort);

  protected readonly dataSource = new MatTableDataSource<DocumentResponse>([]);
  protected readonly loading = signal(false);
  protected readonly columns = ['documentName', 'status', 'pageCount', 'chunkCount', 'sizeBytes', 'uploadedBy', 'uploadDate', 'actions'];
  protected readonly bytes = formatBytes;

  ngOnInit(): void {
    this.load();
  }

  ngAfterViewInit(): void {
    this.dataSource.paginator = this.paginator();
    this.dataSource.sort = this.sort();
  }

  load(): void {
    this.loading.set(true);
    this.documents.list().subscribe({
      next: (docs) => {
        this.dataSource.data = docs;
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  applyFilter(event: Event): void {
    this.dataSource.filter = (event.target as HTMLInputElement).value.trim().toLowerCase();
    this.dataSource.paginator?.firstPage();
  }

  remove(doc: DocumentResponse): void {
    const data: ConfirmDialogData = {
      title: 'Delete document',
      message: `Delete "${doc.documentName}" and all of its ${doc.chunkCount} vector chunks? This cannot be undone.`,
      confirmText: 'Delete'
    };
    this.dialog.open(ConfirmDialogComponent, { data }).afterClosed()
      .pipe(filter(Boolean), switchMap(() => this.documents.delete(doc.id)))
      .subscribe(() => {
        this.notify.success(`Deleted ${doc.documentName}`);
        this.load();
      });
  }

  icon(doc: DocumentResponse): string {
    const name = doc.documentName.toLowerCase();
    return name.endsWith('.pdf') ? 'picture_as_pdf' : name.endsWith('.docx') ? 'article' : 'description';
  }
}
