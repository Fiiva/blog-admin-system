import { ENTER } from '@angular/cdk/keycodes';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import {
  MatAutocompleteModule,
  MatAutocompleteSelectedEvent,
  MatAutocompleteTrigger,
} from '@angular/material/autocomplete';
import { MatChipInputEvent, MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatRadioModule } from '@angular/material/radio';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, finalize, of } from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import {
  EditableArticleStatus,
  PRESET_ARTICLE_TAGS,
} from '../../../core/models/article.model';
import { ArticleService } from '../../../core/services/article.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';
import { noWhitespaceValidator } from '../../../shared/validators/no-whitespace.validator';

@Component({
  selector: 'app-article-form',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatAutocompleteModule,
    MatFormFieldModule,
    MatInputModule,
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
  private readonly destroyRef = inject(DestroyRef);

  private readonly autocompleteTrigger = viewChild(MatAutocompleteTrigger);

  readonly separatorKeysCodes: readonly number[] = [ENTER];

  readonly articleId = signal<number | null>(null);
  readonly originalStatus = signal<EditableArticleStatus | null>(null);
  readonly isEditMode = computed(() => this.articleId() !== null);
  readonly isPublishedLocked = computed(
    () => this.isEditMode() && this.originalStatus() === 'published'
  );
  readonly fromMine = signal(false);
  readonly returnUrl = computed(() => (this.fromMine() ? '/my-articles' : '/articles'));
  readonly backLabel = computed(() => (this.fromMine() ? '返回我的文章' : '返回文章列表'));

  readonly loading = signal(false);
  readonly submitting = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly submitError = signal<string | null>(null);

  readonly availableTags = signal<string[]>([...PRESET_ARTICLE_TAGS]);
  readonly selectedTags = signal<string[]>([]);
  readonly tagInputText = signal('');

  readonly filteredTagSuggestions = computed(() => {
    const query = this.tagInputText().trim().toLowerCase();
    if (!query) {
      return [];
    }
    const selectedLower = new Set(this.selectedTags().map((t) => t.toLowerCase()));
    return this.availableTags().filter(
      (tag) => !selectedLower.has(tag.toLowerCase()) && tag.toLowerCase().includes(query)
    );
  });

  readonly form = this.fb.nonNullable.group({
    title: ['', [Validators.required, noWhitespaceValidator, Validators.maxLength(200)]],
    content: ['', [Validators.required, noWhitespaceValidator]],
    tags: this.fb.nonNullable.control<string[]>([]),
    status: this.fb.nonNullable.control<EditableArticleStatus>('draft', [Validators.required]),
  });

  ngOnInit(): void {
    this.fromMine.set(this.route.snapshot.queryParamMap.get('from') === 'mine');
    this.loadAvailableTags();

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

  private loadAvailableTags(): void {
    this.articleService
      .getAvailableTags()
      .pipe(
        catchError(() => of([] as string[])),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((dbTags) => {
        this.mergeAvailableTags(dbTags);
      });
  }

  loadArticle(id: number): void {
    this.loading.set(true);
    this.loadError.set(null);

    this.articleService
      .getArticleById(id)
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (article) => {
          if (article.status === 'takedown') {
            this.notification.error('此文章已被管理員下架，無法編輯或重新上架');
            void this.router.navigate(['/articles']);
            return;
          }
          if (!this.authService.canEditArticle(article)) {
            this.notification.error('權限不足：僅文章建立者可編輯此文章');
            void this.router.navigate(['/articles']);
            return;
          }

          const uniqueTags = Array.from(new Set(article.tags));
          this.originalStatus.set(article.status as EditableArticleStatus);
          this.mergeAvailableTags(uniqueTags);
          this.selectedTags.set(uniqueTags);
          this.form.setValue({
            title: article.title,
            content: article.content,
            tags: uniqueTags,
            status: article.status as EditableArticleStatus,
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

  onTagInput(value: string): void {
    this.tagInputText.set(value);
  }

  addTagFromInput(event: MatChipInputEvent, inputEl: HTMLInputElement): void {
    if (this.autocompleteTrigger()?.activeOption) {
      return;
    }

    const raw = (event.value || '').trim();
    if (raw) {
      this.appendTag(raw);
    }

    event.chipInput.clear();
    inputEl.value = '';
    this.tagInputText.set('');
    this.autocompleteTrigger()?.closePanel();
  }

  selectSuggestedTag(event: MatAutocompleteSelectedEvent, inputEl: HTMLInputElement): void {
    const selected = String(event.option.value || '').trim();
    if (selected) {
      this.appendTag(selected);
    }

    inputEl.value = '';
    this.tagInputText.set('');
    event.option.deselect();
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
        void this.router.navigate([this.returnUrl()]);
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

  private appendTag(rawTag: string): void {
    if (rawTag.length > 50) {
      this.notification.error('單一標籤長度不可超過 50 字元');
      return;
    }

    const existingMatch = this.availableTags().find(
      (tag) => tag.toLowerCase() === rawTag.toLowerCase()
    );
    const canonical = existingMatch ?? rawTag;

    const alreadySelected = this.selectedTags().some(
      (tag) => tag.toLowerCase() === canonical.toLowerCase()
    );
    if (!alreadySelected) {
      this.syncTags([...this.selectedTags(), canonical]);
    }
    if (!existingMatch) {
      this.mergeAvailableTags([canonical]);
    }
  }

  private mergeAvailableTags(incoming: readonly string[]): void {
    const map = new Map<string, string>();
    for (const tag of this.availableTags()) {
      map.set(tag.toLowerCase(), tag);
    }
    for (const tag of incoming) {
      const cleaned = tag.trim();
      if (cleaned && !map.has(cleaned.toLowerCase())) {
        map.set(cleaned.toLowerCase(), cleaned);
      }
    }
    this.availableTags.set(Array.from(map.values()));
  }

  private syncTags(tags: string[]): void {
    this.selectedTags.set(tags);
    this.form.controls.tags.setValue(tags);
    this.form.controls.tags.markAsDirty();
  }
}
