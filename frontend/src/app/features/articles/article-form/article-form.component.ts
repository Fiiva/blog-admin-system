import { COMMA, ENTER } from '@angular/cdk/keycodes';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatChipInputEvent, MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatRadioModule } from '@angular/material/radio';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import {
  ArticleStatus,
  PRESET_ARTICLE_TAGS,
} from '../../../core/models/article.model';
import { ArticleService } from '../../../core/services/article.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';

@Component({
  selector: 'app-article-form',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatCheckboxModule,
    MatChipsModule,
    MatRadioModule,
    MatProgressSpinnerModule,
    SvgIconComponent,
  ],
  templateUrl: './article-form.component.html',
  styleUrl: './article-form.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticleFormComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly articleService = inject(ArticleService);
  private readonly authService = inject(AuthService);
  private readonly notification = inject(NotificationService);

  readonly presetTags = PRESET_ARTICLE_TAGS;
  readonly separatorKeysCodes: readonly number[] = [ENTER, COMMA];

  readonly articleId = signal<number | null>(null);
  readonly isEditMode = computed(() => this.articleId() !== null);

  readonly loading = signal(false);
  readonly submitting = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly submitError = signal<string | null>(null);
  readonly selectedTags = signal<string[]>([]);

  readonly customTags = computed(() =>
    this.selectedTags().filter((tag) => !this.presetTags.includes(tag))
  );

  readonly form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    content: ['', [Validators.required]],
    tags: this.fb.nonNullable.control<string[]>([]),
    status: this.fb.nonNullable.control<ArticleStatus>('draft', [Validators.required]),
  });

  ngOnInit(): void {
    const idParam = this.route.snapshot.paramMap.get('id');
    if (idParam) {
      const parsedId = Number(idParam);
      if (!Number.isInteger(parsedId) || parsedId <= 0) {
        this.notification.error('無效的文章編號');
        void this.router.navigate(['/articles']);
        return;
      }
      this.articleId.set(parsedId);
      this.loadArticle(parsedId);
    }
  }

  loadArticle(id: number): void {
    this.loading.set(true);
    this.loadError.set(null);

    this.articleService
      .getArticleById(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (article) => {
          if (!this.authService.canModifyArticle(article.authorId)) {
            this.notification.error('權限不足：編輯者僅可編輯自己建立的文章');
            void this.router.navigate(['/articles']);
            return;
          }

          const uniqueTags = Array.from(new Set(article.tags));
          this.selectedTags.set(uniqueTags);
          this.form.setValue({
            title: article.title,
            content: article.content,
            tags: uniqueTags,
            status: article.status,
          });
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse) {
            const apiError = err.error as Partial<ErrorResponse> | null;
            this.loadError.set(apiError?.message || '無法載入文章內容，請重試');
          } else {
            this.loadError.set('載入文章時發生未預期錯誤');
          }
        },
      });
  }

  isPresetSelected(tag: string): boolean {
    return this.selectedTags().includes(tag);
  }

  togglePresetTag(tag: string, checked: boolean): void {
    const current = this.selectedTags();
    const updated = checked
      ? Array.from(new Set([...current, tag]))
      : current.filter((item) => item !== tag);
    this.syncTags(updated);
  }

  addCustomTag(event: MatChipInputEvent): void {
    const value = (event.value || '').trim();
    if (value) {
      if (value.length > 50) {
        this.notification.error('單一標籤長度不可超過 50 字元');
      } else {
        const updated = Array.from(new Set([...this.selectedTags(), value]));
        this.syncTags(updated);
      }
    }
    event.chipInput?.clear();
  }

  removeTag(tag: string): void {
    const updated = this.selectedTags().filter((item) => item !== tag);
    this.syncTags(updated);
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.submitError.set(null);

    const payload = {
      title: this.form.controls.title.value.trim(),
      content: this.form.controls.content.value.trim(),
      tags: this.selectedTags(),
      status: this.form.controls.status.value,
    };

    const id = this.articleId();
    const request$ =
      id !== null
        ? this.articleService.updateArticle(id, payload)
        : this.articleService.createArticle(payload);

    request$.pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: () => {
        this.notification.success(id !== null ? '文章已成功更新' : '文章已成功建立');
        void this.router.navigate(['/articles']);
      },
      error: (err: unknown) => {
        if (err instanceof HttpErrorResponse) {
          const apiError = err.error as Partial<ErrorResponse> | null;
          this.submitError.set(apiError?.message || '儲存文章失敗，請檢查輸入欄位後再試');
        } else {
          this.submitError.set('儲存文章時發生未預期錯誤');
        }
      },
    });
  }

  private syncTags(tags: string[]): void {
    this.selectedTags.set(tags);
    this.form.controls.tags.setValue(tags);
    this.form.controls.tags.markAsDirty();
  }
}
