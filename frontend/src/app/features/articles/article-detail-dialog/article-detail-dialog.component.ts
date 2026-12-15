import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { Article } from '../../../core/models/article.model';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';

@Component({
  selector: 'app-article-detail-dialog',
  standalone: true,
  imports: [DatePipe, SvgIconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [
    `
      .reader-wrap {
        padding: 32px 34px 20px;
      }

      .reader-top {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        margin-bottom: 14px;
      }

      .badge-row {
        display: flex;
        align-items: center;
        flex-wrap: wrap;
        gap: 8px;
      }

      .status-pill {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        font-size: 0.76rem;
        font-weight: 500;
        padding: 3px 10px;
        border-radius: 999px;
        background-color: var(--status-draft-bg);
        color: var(--status-draft-ink);

        .dot {
          width: 6px;
          height: 6px;
          border-radius: 50%;
          background-color: var(--ink-muted);
        }

        &.published {
          background-color: var(--status-published-bg);
          color: var(--status-published-ink);
          .dot {
            background-color: var(--status-published-ink);
          }
        }

        &.takedown {
          background-color: var(--status-takedown-bg);
          color: var(--status-takedown-ink);
          .dot {
            background-color: var(--status-takedown-ink);
          }
        }
      }

      .edited-badge {
        display: inline-flex;
        align-items: center;
        gap: 5px;
        font-size: 0.74rem;
        font-weight: 500;
        padding: 2px 9px;
        border-radius: 999px;
        background-color: var(--status-edited-bg);
        color: var(--status-edited-ink);
        border: 1px solid var(--status-edited-border);
      }

      .close-icon-btn {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        width: 32px;
        height: 32px;
        border: none;
        border-radius: 999px;
        background: transparent;
        color: var(--ink-muted);
        cursor: pointer;
        transition: background-color var(--transition-fast), color var(--transition-fast);

        &:hover {
          background-color: var(--bg-subtle);
          color: var(--ink-primary);
        }
      }

      h2 {
        margin: 0 0 12px;
        font-family: var(--font-serif);
        font-size: 1.55rem;
        font-weight: 700;
        color: var(--ink-primary);
        line-height: 1.38;
        letter-spacing: -0.02em;
      }

      .meta-list {
        display: flex;
        align-items: center;
        flex-wrap: nowrap;
        gap: 16px;
        padding-bottom: 18px;
        border-bottom: 1px solid var(--border-hairline);
        font-size: 0.8rem;
        color: var(--ink-muted);
        font-variant-numeric: tabular-nums;
        overflow-x: auto;
        scrollbar-width: thin;
      }

      .meta-item {
        display: inline-flex;
        align-items: center;
        gap: 5px;
        white-space: nowrap;
        flex-shrink: 0;
      }

      .meta-item.author-item {
        flex-shrink: 1;
        min-width: 0;

        span {
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
        }
      }

      .meta-item.edited-time {
        color: var(--status-edited-ink);
        font-weight: 500;
      }

      .meta-item.takedown-time {
        color: var(--status-takedown-ink);
        font-weight: 500;
      }

      .tags-section {
        display: flex;
        align-items: center;
        flex-wrap: wrap;
        gap: 6px;
        margin-top: 16px;
      }

      .tag-chip {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        font-size: 0.74rem;
        font-weight: 500;
        color: var(--ink-secondary);
        background-color: var(--bg-subtle);
        padding: 3px 10px;
        border-radius: 999px;
      }

      .content-body {
        margin-top: 20px;
        padding: 22px 24px;
        background-color: var(--bg-canvas);
        border: 1px solid var(--border-hairline);
        border-radius: var(--radius-sm);
        color: var(--ink-primary);
        font-size: 0.96rem;
        line-height: 1.9;
        white-space: pre-wrap;
        word-break: break-word;
        max-height: 48vh;
        overflow-y: auto;
      }

      .reader-footer {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 16px;
        padding: 16px 34px 24px;
        border-top: 1px solid var(--border-hairline);
      }

      .footer-takedown-note {
        margin: 0;
        display: inline-flex;
        align-items: center;
        gap: 7px;
        text-align: left;
        color: var(--status-takedown-ink);
        font-size: 0.82rem;
        line-height: 1.5;
      }

      .close-btn {
        margin-left: auto;
        flex-shrink: 0;
        height: 38px;
        padding: 0 18px;
        border: 1px solid var(--border-hairline);
        border-radius: var(--radius-sm);
        background: transparent;
        color: var(--ink-primary);
        font-family: var(--font-sans);
        font-size: 0.86rem;
        font-weight: 500;
        cursor: pointer;
        transition: background-color var(--transition-fast);

        &:hover {
          background-color: var(--bg-subtle);
        }
      }

      @media (max-width: 600px) {
        .reader-wrap {
          padding: 22px 20px 16px;
        }

        .reader-footer {
          padding: 14px 20px 20px;
        }

        h2 {
          font-size: 1.3rem;
        }
      }
    `,
  ],
  template: `
    <div class="reader-wrap">
      <div class="reader-top">
        <div class="badge-row">
          <span
            class="status-pill"
            [class.published]="article.status === 'published'"
            [class.takedown]="article.status === 'takedown'"
          >
            <span class="dot"></span>
            <span>
              @switch (article.status) {
                @case ('published') {
                  已發佈
                }
                @case ('takedown') {
                  已下架
                }
                @default {
                  草稿
                }
              }
            </span>
          </span>

          @if (article.edited && article.lastEditedAt) {
            <span class="edited-badge">
              <app-svg-icon name="edit" [size]="12" />
              <span>已編輯</span>
            </span>
          }
        </div>

        <button type="button" class="close-icon-btn" aria-label="關閉文章檢視" (click)="close()">
          <app-svg-icon name="close" [size]="18" />
        </button>
      </div>

      <h2>{{ article.title }}</h2>

      <div class="meta-list">
        <span class="meta-item author-item" [title]="article.authorName">
          <app-svg-icon name="user" [size]="14" />
          <span>{{ article.authorName }}</span>
        </span>
        <span class="meta-item">
          <app-svg-icon name="clock" [size]="14" />
          <span>建立於 {{ article.createdAt | date: 'yyyy/MM/dd HH:mm' }}</span>
        </span>
        @if (article.edited && article.lastEditedAt) {
          <span class="meta-item edited-time">
            <app-svg-icon name="edit" [size]="14" />
            <span>最後編輯 {{ article.lastEditedAt | date: 'yyyy/MM/dd HH:mm' }}</span>
          </span>
        }
        @if (article.status === 'takedown' && article.takedownAt) {
          <span class="meta-item takedown-time">
            <app-svg-icon name="ban" [size]="14" />
            <span>下架於 {{ article.takedownAt | date: 'yyyy/MM/dd HH:mm' }}</span>
          </span>
        }
      </div>

      @if (article.tags.length > 0) {
        <div class="tags-section">
          @for (tag of article.tags; track tag) {
            <span class="tag-chip">
              <app-svg-icon name="tag" [size]="12" />
              <span>{{ tag }}</span>
            </span>
          }
        </div>
      }

      <div class="content-body">{{ article.content }}</div>
    </div>

    <div class="reader-footer">
      @if (article.status === 'takedown') {
        <p class="footer-takedown-note" role="alert">
          <app-svg-icon name="ban" [size]="15" />
          <span>下架後其他一般使用者將無法檢視，且作者無法重新編輯或上架。</span>
        </p>
      }
      <button type="button" class="close-btn" (click)="close()">關閉</button>
    </div>
  `,
})
export class ArticleDetailDialogComponent {
  readonly article = inject<Article>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject(MatDialogRef<ArticleDetailDialogComponent>);

  close(): void {
    this.dialogRef.close();
  }
}
