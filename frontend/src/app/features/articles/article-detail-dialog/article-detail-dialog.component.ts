import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { Article } from '../../../core/models/article.model';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';

@Component({
  selector: 'app-article-detail-dialog',
  standalone: true,
  imports: [DatePipe, MatDialogModule, MatButtonModule, SvgIconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [
    `
      .detail-header {
        display: flex;
        flex-direction: column;
        gap: 10px;
        padding-bottom: 14px;
        border-bottom: 1px solid #e2e8f0;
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
        font-size: 0.78rem;
        font-weight: 600;
        padding: 4px 10px;
        border-radius: 999px;
        background: #f1f5f9;
        color: #475569;

        .dot {
          width: 7px;
          height: 7px;
          border-radius: 50%;
          background: #94a3b8;
        }

        &.published {
          background: #ecfdf5;
          color: #047857;
          .dot {
            background: #10b981;
          }
        }

        &.takedown {
          background: #fef2f2;
          color: #b91c1c;
          .dot {
            background: #dc2626;
          }
        }
      }

      .edited-badge {
        display: inline-flex;
        align-items: center;
        gap: 5px;
        font-size: 0.76rem;
        font-weight: 600;
        padding: 3px 10px;
        border-radius: 999px;
        background: #fffbeb;
        color: #b45309;
        border: 1px solid #fde68a;
      }

      h2 {
        margin: 0;
        font-size: 1.3rem;
        font-weight: 700;
        color: #0f172a;
        line-height: 1.4;
      }

      .meta-list {
        display: flex;
        flex-wrap: wrap;
        gap: 10px 18px;
        font-size: 0.82rem;
        color: #64748b;
      }

      .meta-item {
        display: inline-flex;
        align-items: center;
        gap: 5px;
      }

      .meta-item.edited-time {
        color: #b45309;
        font-weight: 500;
      }

      .takedown-banner {
        display: flex;
        align-items: flex-start;
        gap: 10px;
        margin-top: 14px;
        padding: 12px 14px;
        border-radius: 10px;
        background: #fef2f2;
        border: 1px solid #fecaca;
        color: #991b1b;
        font-size: 0.85rem;
        line-height: 1.5;
      }

      .tags-section {
        display: flex;
        align-items: center;
        flex-wrap: wrap;
        gap: 6px;
        margin-top: 14px;
      }

      .tag-chip {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        font-size: 0.76rem;
        font-weight: 500;
        color: #334155;
        background: #f1f5f9;
        border: 1px solid #e2e8f0;
        padding: 2px 9px;
        border-radius: 6px;
      }

      .content-body {
        margin-top: 18px;
        padding: 16px 18px;
        background: #f8fafc;
        border: 1px solid #e2e8f0;
        border-radius: 10px;
        color: #1e293b;
        font-size: 0.94rem;
        line-height: 1.8;
        white-space: pre-wrap;
        word-break: break-word;
        max-height: 46vh;
        overflow-y: auto;
      }

      .dialog-actions {
        display: flex;
        justify-content: flex-end;
        padding-top: 14px;
      }
    `,
  ],
  template: `
    <div mat-dialog-content>
      <div class="detail-header">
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

        <h2>{{ article.title }}</h2>

        <div class="meta-list">
          <span class="meta-item">
            <app-svg-icon name="user" [size]="14" />
            <span>作者：{{ article.authorName }}</span>
          </span>
          <span class="meta-item">
            <app-svg-icon name="clock" [size]="14" />
            <span>建立時間：{{ article.createdAt | date: 'yyyy/MM/dd HH:mm' }}</span>
          </span>
          @if (article.edited && article.lastEditedAt) {
            <span class="meta-item edited-time">
              <app-svg-icon name="edit" [size]="14" />
              <span>最後編輯：{{ article.lastEditedAt | date: 'yyyy/MM/dd HH:mm' }}</span>
            </span>
          }
        </div>
      </div>

      @if (article.status === 'takedown') {
        <div class="takedown-banner" role="alert">
          <app-svg-icon name="ban" [size]="18" />
          <div>
            此文章已於
            <strong>{{ article.takedownAt | date: 'yyyy/MM/dd HH:mm' }}</strong>
            由管理員下架。下架後的文章不會對其他一般使用者顯示，且無法再編輯或重新上架。
          </div>
        </div>
      }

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

    <div mat-dialog-actions class="dialog-actions">
      <button mat-stroked-button type="button" (click)="close()">關閉</button>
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
