import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { SvgIconComponent } from '../svg-icon/svg-icon.component';

export interface ConfirmDialogData {
  title: string;
  message: string;
  confirmLabel?: string;
  cancelLabel?: string;
  danger?: boolean;
}

@Component({
  selector: 'app-confirm-dialog',
  standalone: true,
  imports: [SvgIconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [
    `
      .confirm-body {
        padding: 28px 28px 20px;
      }

      .dialog-header {
        display: flex;
        align-items: center;
        gap: 12px;
        margin-bottom: 12px;
      }

      .icon-badge {
        width: 36px;
        height: 36px;
        border-radius: 999px;
        display: inline-flex;
        align-items: center;
        justify-content: center;
        background: var(--status-takedown-bg);
        color: var(--status-takedown-ink);
        border: 1px solid var(--status-takedown-border);
      }

      .icon-badge.info {
        background: var(--bg-subtle);
        color: var(--ink-primary);
        border-color: var(--border-hairline);
      }

      h2 {
        margin: 0;
        font-family: var(--font-serif);
        font-size: 1.2rem;
        font-weight: 600;
        color: var(--ink-primary);
      }

      .dialog-message {
        margin: 0;
        color: var(--ink-secondary);
        line-height: 1.7;
        font-size: 0.92rem;
      }

      .dialog-actions {
        display: flex;
        justify-content: flex-end;
        gap: 10px;
        padding: 16px 28px 24px;
        border-top: 1px solid var(--border-hairline);
      }

      .cancel-btn {
        border: 1px solid var(--border-hairline);
        background: transparent;
        color: var(--ink-secondary);
        padding: 8px 16px;
        border-radius: var(--radius-sm);
        font-family: var(--font-sans);
        font-size: 0.875rem;
        font-weight: 500;
        cursor: pointer;
        transition: background-color var(--transition-fast), color var(--transition-fast);

        &:hover {
          background-color: var(--bg-subtle);
          color: var(--ink-primary);
        }
      }

      .confirm-btn {
        border: none;
        background: var(--ink-primary);
        color: var(--bg-canvas);
        padding: 8px 18px;
        border-radius: var(--radius-sm);
        font-family: var(--font-sans);
        font-size: 0.875rem;
        font-weight: 500;
        cursor: pointer;
        transition: opacity var(--transition-fast);

        &:hover {
          opacity: 0.9;
        }

        &.danger {
          background: var(--status-takedown-ink);
          color: #ffffff;
        }
      }
    `,
  ],
  template: `
    <div class="confirm-body">
      <div class="dialog-header">
        <span class="icon-badge" [class.info]="data.danger === false">
          <app-svg-icon name="alert" [size]="18" />
        </span>
        <h2>{{ data.title }}</h2>
      </div>
      <p class="dialog-message">{{ data.message }}</p>
    </div>

    <div class="dialog-actions">
      <button type="button" class="cancel-btn" (click)="close(false)">
        {{ data.cancelLabel || '取消' }}
      </button>
      <button
        type="button"
        class="confirm-btn"
        [class.danger]="data.danger !== false"
        (click)="close(true)"
      >
        {{ data.confirmLabel || '確認刪除' }}
      </button>
    </div>
  `,
})
export class ConfirmDialogComponent {
  readonly data = inject<ConfirmDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject(MatDialogRef<ConfirmDialogComponent>);

  close(confirmed: boolean): void {
    this.dialogRef.close(confirmed);
  }
}
