import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { environment } from '../../../../environments/environment';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { ArticleFormComponent } from './article-form.component';

describe('ArticleFormComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ArticleFormComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            currentUser: () => ({ id: 2, name: '林怡君', email: 'user1@blog.com', role: 'USER' }),
          },
        },
        {
          provide: NotificationService,
          useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn() },
        },
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('rejects whitespace-only title and content via noWhitespaceValidator', () => {
    const fixture = TestBed.createComponent(ArticleFormComponent);
    fixture.detectChanges();

    const tagsReq = httpMock.expectOne(`${environment.apiUrl}/articles/tags`);
    tagsReq.flush(['Angular', 'Spring Boot']);

    const component = fixture.componentInstance;
    component.form.setValue({
      title: '     ',
      content: '\n\t   ',
      tags: [],
      status: 'draft',
    });

    expect(component.form.invalid).toBe(true);
    expect(component.form.controls.title.hasError('whitespace')).toBe(true);
    expect(component.form.controls.content.hasError('whitespace')).toBe(true);

    component.form.patchValue({
      title: '前端表單驗證整理',
      content: '這是一篇包含實質內容的文章。',
    });

    expect(component.form.valid).toBe(true);
  });

  it('locks and grays out draft option in DOM when editing an already-published article', () => {
    const fixture = TestBed.createComponent(ArticleFormComponent);
    fixture.detectChanges();

    httpMock.expectOne(`${environment.apiUrl}/articles/tags`).flush([]);

    const component = fixture.componentInstance;
    component.articleId.set(10);
    component.originalStatus.set('published');
    fixture.detectChanges();

    const hostEl = fixture.nativeElement as HTMLElement;
    const radioCards = hostEl.querySelectorAll('.radio-card');
    const draftCard = radioCards[0];
    const draftRadioInput = hostEl.querySelector('input[type="radio"][value="draft"]') as HTMLInputElement;

    expect(component.isPublishedLocked()).toBe(true);
    expect(draftCard.classList.contains('disabled')).toBe(true);
    expect(draftCard.getAttribute('aria-disabled')).toBe('true');
    expect(draftRadioInput.disabled).toBe(true);
    expect(hostEl.textContent).toContain('文章已公開發佈，無法再改回草稿');
    expect(hostEl.textContent).not.toContain('儲存變更後將自動更新最後編輯時間並於頁面標示「已編輯」');
  });

  it('keeps draft option enabled and shows draft publishing note when editing a draft article', () => {
    const fixture = TestBed.createComponent(ArticleFormComponent);
    fixture.detectChanges();

    httpMock.expectOne(`${environment.apiUrl}/articles/tags`).flush([]);

    const component = fixture.componentInstance;
    component.articleId.set(10);
    component.originalStatus.set('draft');
    fixture.detectChanges();

    const hostEl = fixture.nativeElement as HTMLElement;
    const draftCard = hostEl.querySelectorAll('.radio-card')[0];
    const draftRadioInput = hostEl.querySelector('input[type="radio"][value="draft"]') as HTMLInputElement;

    expect(component.isPublishedLocked()).toBe(false);
    expect(draftCard.classList.contains('disabled')).toBe(false);
    expect(draftCard.getAttribute('aria-disabled')).toBe('false');
    expect(draftRadioInput.disabled).toBe(false);
    expect(hostEl.textContent).toContain('草稿直接發佈上架後不會標示「已編輯」；發佈後再修改才會記錄編輯時間');
    expect(hostEl.textContent).not.toContain('儲存變更後將自動更新最後編輯時間並於頁面標示「已編輯」');
  });
});
