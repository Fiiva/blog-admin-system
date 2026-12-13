import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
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
  imports: [MatDialogModule, MatButtonModule, SvgIconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [
    `
      .dialog-header {
        display: flex;
        align-items: center;
        gap: 12px;
        margin-bottom: 8px;
      }

      .icon-badge {
        width: 40px;
        height: 40px;
        border-radius: 10px;
        display: inline-flex;
        align-items: center;
        justify-content: center;
        background: #fef2f2;
        color: #dc2626;
      }

      .icon-badge.info {
        background: #eff6ff;
        color: #2563eb;
      }

      h2 {
        margin: 0;
        font-size: 1.125rem;
        font-weight: 600;
        color: #0f172a;
      }

      .dialog-message {
        margin: 8px 0 0;
        color: #475569;
        line-height: 1.6;
        font-size: 0.9375rem;
      }

      .dialog-actions {
        display: flex;
        justify-content: flex-end;
        gap: 8px;
        padding-top: 16px;
      }

      .danger-btn {
        background-color: #dc2626 !important;
        color: #ffffff !important;
      }
    `,
  ],
  template: `
    <div mat-dialog-content>
      <div class="dialog-header">
        <span class="icon-badge" [class.info]="!data.danger">
          <app-svg-icon name="alert" [size]="20" />
        </span>
        <h2>{{ data.title }}</h2>
      </div>
      <p class="dialog-message">{{ data.message }}</p>
    </div>

    <div mat-dialog-actions class="dialog-actions">
      <button mat-stroked-button type="button" (click)="close(false)">
        {{ data.cancelLabel || '取消' }}
      </button>
      <button
        mat-flat-button
        type="button"
        [class.danger-btn]="data.danger !== false"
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
