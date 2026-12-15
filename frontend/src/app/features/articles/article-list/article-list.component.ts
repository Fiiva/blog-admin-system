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
import { debounceTime, distinctUntilChanged, finalize } from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import { Article, ArticleStatus } from '../../../core/models/article.model';
import { ArticleService } from '../../../core/services/article.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import {
  ConfirmDialogComponent,
  ConfirmDialogData,
} from '../../../shared/components/confirm-dialog/confirm-dialog.component';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';
import { ArticleDetailDialogComponent } from '../article-detail-dialog/article-detail-dialog.component';

interface StatusOption {
  value: ArticleStatus | '';
  label: string;
}

@Component({
  selector: 'app-article-list',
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
  templateUrl: './article-list.component.html',
  styleUrl: './article-list.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticleListComponent implements OnInit {
  private readonly articleService = inject(ArticleService);
  private readonly authService = inject(AuthService);
  private readonly notification = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly searchControl = new FormControl('', { nonNullable: true });
  readonly statusFilter = signal<ArticleStatus | ''>('');

  readonly articles = signal<Article[]>([]);
  readonly totalElements = signal(0);
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);

  readonly loading = signal(false);
  readonly initialized = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly busyArticleId = signal<number | null>(null);

  readonly currentUser = this.authService.currentUser;
  readonly isAdmin = this.authService.isAdmin;
  readonly isUser = this.authService.isUser;

  readonly statusOptions = computed<readonly StatusOption[]>(() =>
    this.isUser()
      ? [
          { value: '', label: '全部' },
          { value: 'published', label: '已發佈' },
          { value: 'draft', label: '草稿' },
          { value: 'takedown', label: '已下架' },
        ]
      : [
          { value: '', label: '全部' },
          { value: 'published', label: '已發佈' },
          { value: 'takedown', label: '已下架' },
        ]
  );

  readonly hasActiveFilters = computed(
    () => this.searchKeyword().trim().length > 0 || this.statusFilter() !== ''
  );

  private readonly searchKeyword = signal('');

  ngOnInit(): void {
    this.searchControl.valueChanges
      .pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed(this.destroyRef))
      .subscribe((value) => {
        this.searchKeyword.set(value);
        this.pageIndex.set(0);
        this.loadArticles();
      });

    this.loadArticles();
  }

  loadArticles(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.articleService
      .getArticles({
        title: this.searchKeyword(),
        status: this.statusFilter(),
        page: this.pageIndex(),
        size: this.pageSize(),
      })
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.initialized.set(true);
        })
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
              apiError?.message || '載入文章列表時發生錯誤，請點擊重試'
            );
          } else {
            this.errorMessage.set('載入文章列表時發生未預期錯誤');
          }
        },
      });
  }

  onStatusChange(value: ArticleStatus | ''): void {
    if (this.statusFilter() === value) {
      return;
    }
    this.statusFilter.set(value);
    this.pageIndex.set(0);
    this.loadArticles();
  }

  clearSearch(): void {
    this.searchControl.setValue('');
  }

  resetAllFilters(): void {
    this.searchControl.setValue('', { emitEvent: false });
    this.searchKeyword.set('');
    this.statusFilter.set('');
    this.pageIndex.set(0);
    this.loadArticles();
  }

  onPageChange(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.loadArticles();
  }

  canEdit(article: Article): boolean {
    return this.authService.canEditArticle(article);
  }

  canDelete(article: Article): boolean {
    return this.authService.canDeleteArticle(article);
  }

  canTakedown(article: Article): boolean {
    return this.authService.canTakedownArticle(article);
  }

  isOwnArticle(article: Article): boolean {
    return this.currentUser()?.id === article.authorId;
  }

  viewArticle(article: Article): void {
    this.dialog.open(ArticleDetailDialogComponent, {
      width: '720px',
      maxWidth: '94vw',
      data: article,
    });
  }

  editArticle(article: Article): void {
    void this.router.navigate(['/articles', article.id, 'edit']);
  }

  confirmTakedown(article: Article): void {
    const dialogData: ConfirmDialogData = {
      title: '確認下架文章',
      message: `您確定要將「${article.title}」下架嗎？下架後其他一般使用者將無法檢視，且作者無法重新上架。`,
      confirmLabel: '確認下架',
      cancelLabel: '取消',
      danger: true,
    };

    const ref = this.dialog.open(ConfirmDialogComponent, {
      width: '440px',
      maxWidth: '92vw',
      data: dialogData,
    });

    ref.afterClosed().subscribe((confirmed: boolean | undefined) => {
      if (confirmed) {
        this.takedownArticle(article);
      }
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

  private takedownArticle(article: Article): void {
    this.busyArticleId.set(article.id);

    this.articleService
      .takedownArticle(article.id)
      .pipe(finalize(() => this.busyArticleId.set(null)))
      .subscribe({
        next: () => {
          this.notification.success(`已下架文章「${article.title}」`);
          this.loadArticles();
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse && err.status !== 401 && err.status !== 403) {
            const apiError = err.error as Partial<ErrorResponse> | null;
            this.notification.error(apiError?.message || '下架文章失敗，請稍後再試');
          }
        },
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
          this.loadArticles();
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
