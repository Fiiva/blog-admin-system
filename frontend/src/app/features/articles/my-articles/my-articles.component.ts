import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import {
  catchError,
  debounceTime,
  distinctUntilChanged,
  filter,
  finalize,
  fromEvent,
  merge,
  of,
} from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import {
  Article,
  ArticleStatus,
  MyArticleSummary,
} from '../../../core/models/article.model';
import { ArticleService } from '../../../core/services/article.service';
import { NotificationService } from '../../../core/services/notification.service';
import {
  ConfirmDialogComponent,
  ConfirmDialogData,
} from '../../../shared/components/confirm-dialog/confirm-dialog.component';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';
import { ArticleDetailDialogComponent } from '../article-detail-dialog/article-detail-dialog.component';

@Component({
  selector: 'app-my-articles',
  standalone: true,
  imports: [
    DatePipe,
    ReactiveFormsModule,
    RouterLink,
    MatPaginatorModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
    SvgIconComponent,
  ],
  templateUrl: './my-articles.component.html',
  styleUrl: './my-articles.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyArticlesComponent implements OnInit {
  private readonly articleService = inject(ArticleService);
  private readonly notification = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly searchControl = new FormControl('', { nonNullable: true });
  readonly statusFilter = signal<ArticleStatus | ''>('');

  readonly summary = signal<MyArticleSummary>({
    total: 0,
    published: 0,
    draft: 0,
    takedown: 0,
  });

  readonly articles = signal<Article[]>([]);
  readonly totalElements = signal(0);
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);

  readonly loading = signal(false);
  readonly initialized = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly busyArticleId = signal<number | null>(null);

  readonly hasActiveFilters = computed(
    () => this.searchKeyword().trim().length > 0 || this.statusFilter() !== ''
  );

  private readonly searchKeyword = signal('');
  private summaryRequestId = 0;

  ngOnInit(): void {
    this.searchControl.valueChanges
      .pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed(this.destroyRef))
      .subscribe((value) => {
        this.searchKeyword.set(value);
        this.pageIndex.set(0);
        this.loadMyArticles();
      });

    merge(
      fromEvent(window, 'focus'),
      fromEvent(document, 'visibilitychange').pipe(
        filter(() => document.visibilityState === 'visible')
      )
    )
      .pipe(
        debounceTime(200),
        filter(() => document.visibilityState === 'visible' && this.dialog.openDialogs.length === 0),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe(() => {
        this.loadMyArticles();
      });

    this.loadMyArticles();
  }

  loadSummary(): void {
    const requestId = ++this.summaryRequestId;
    this.articleService
      .getMySummary()
      .pipe(
        catchError(() => of(null)),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((res) => {
        if (res && requestId === this.summaryRequestId) {
          this.summary.set(res);
        }
      });
  }

  loadMyArticles(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.loadSummary();

    this.articleService
      .getMyArticles({
        title: this.searchKeyword(),
        status: this.statusFilter(),
        page: this.pageIndex(),
        size: this.pageSize(),
      })
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.initialized.set(true);
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (res) => {
          this.articles.set(res.content);
          this.totalElements.set(res.totalElements);
          this.pageIndex.set(res.page);
          this.pageSize.set(res.size);
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse) {
            const apiError = err.error as Partial<ErrorResponse> | null;
            this.errorMessage.set(
              apiError?.message || '載入我的文章時發生錯誤，請點擊重試'
            );
          } else {
            this.errorMessage.set('載入我的文章時發生未預期錯誤');
          }
        },
      });
  }

  selectStatus(status: ArticleStatus | ''): void {
    this.statusFilter.set(status);
    this.pageIndex.set(0);
    this.loadMyArticles();
  }

  clearSearch(): void {
    this.searchControl.setValue('');
  }

  resetAllFilters(): void {
    this.searchControl.setValue('', { emitEvent: false });
    this.searchKeyword.set('');
    this.statusFilter.set('');
    this.pageIndex.set(0);
    this.loadMyArticles();
  }

  onPageChange(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.loadMyArticles();
  }

  viewArticle(article: Article): void {
    this.dialog.open(ArticleDetailDialogComponent, {
      width: '860px',
      maxWidth: '94vw',
      data: article,
    });
  }

  editArticle(article: Article): void {
    void this.router.navigate(['/articles', article.id, 'edit'], {
      queryParams: { from: 'mine' },
    });
  }

  confirmDelete(article: Article): void {
    const dialogData: ConfirmDialogData = {
      title: '確認刪除文章',
      message: `您確定要永久刪除「${article.title}」嗎？此操作無法復原。`,
      confirmLabel: '確認刪除',
      cancelLabel: '取消',
      danger: true,
    };

    const ref = this.dialog.open(ConfirmDialogComponent, {
      width: '420px',
      maxWidth: '92vw',
      data: dialogData,
    });

    ref.afterClosed().subscribe((confirmed: boolean | undefined) => {
      if (confirmed) {
        this.deleteArticle(article);
      }
    });
  }

  private deleteArticle(article: Article): void {
    this.busyArticleId.set(article.id);

    this.articleService
      .deleteArticle(article.id)
      .pipe(finalize(() => this.busyArticleId.set(null)))
      .subscribe({
        next: () => {
          this.notification.success(`已刪除文章「${article.title}」`);
          if (this.articles().length === 1 && this.pageIndex() > 0) {
            this.pageIndex.update((p) => p - 1);
          }
          this.loadMyArticles();
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse && err.status !== 401 && err.status !== 403) {
            const apiError = err.error as Partial<ErrorResponse> | null;
            this.notification.error(apiError?.message || '刪除文章失敗，請稍後再試');
          }
        },
      });
  }
}
