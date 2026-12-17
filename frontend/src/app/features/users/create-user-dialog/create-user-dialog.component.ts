import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { finalize } from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import { UserRole } from '../../../core/models/auth.model';
import { NotificationService } from '../../../core/services/notification.service';
import { UserService } from '../../../core/services/user.service';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';
import { noWhitespaceValidator } from '../../../shared/validators/no-whitespace.validator';

@Component({
  selector: 'app-create-user-dialog',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatProgressSpinnerModule,
    SvgIconComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [
    `
      .dialog-body {
        padding: 28px 28px 18px;
      }

      .dialog-top {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
      }

      .dialog-title {
        margin: 0;
        font-family: var(--font-serif);
        font-size: 1.3rem;
        font-weight: 700;
        color: var(--ink-primary);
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

        &:hover:not(:disabled) {
          background-color: var(--bg-subtle);
          color: var(--ink-primary);
        }
      }

      .dialog-subtitle {
        margin: 6px 0 20px;
        font-size: 0.85rem;
        color: var(--ink-muted);
      }

      .alert-error {
        display: flex;
        align-items: center;
        gap: 8px;
        padding: 10px 12px;
        border-radius: var(--radius-sm);
        background-color: var(--status-takedown-bg);
        border: 1px solid var(--status-takedown-border);
        color: var(--status-takedown-ink);
        font-size: 0.84rem;
        margin-bottom: 14px;
      }

      .user-form {
        display: flex;
        flex-direction: column;
        gap: 6px;
        min-width: 300px;
      }

      .full-width {
        width: 100%;
      }

      .dialog-actions {
        display: flex;
        justify-content: flex-end;
        gap: 10px;
        padding: 16px 28px 24px;
        border-top: 1px solid var(--border-hairline);
      }

      .cancel-btn {
        height: 38px;
        padding: 0 16px;
        border: 1px solid var(--border-hairline);
        border-radius: var(--radius-sm);
        background: transparent;
        color: var(--ink-secondary);
        font-family: var(--font-sans);
        font-size: 0.86rem;
        font-weight: 500;
        cursor: pointer;

        &:hover:not(:disabled) {
          background-color: var(--bg-subtle);
          color: var(--ink-primary);
        }
      }

      .submit-btn {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: 8px;
        height: 38px;
        padding: 0 18px;
        border: none;
        border-radius: var(--radius-sm);
        background-color: var(--accent-ink);
        color: var(--bg-canvas);
        font-family: var(--font-sans);
        font-size: 0.86rem;
        font-weight: 500;
        cursor: pointer;

        &:hover:not(:disabled) {
          background-color: var(--accent-ink-hover);
        }

        &:disabled {
          opacity: 0.6;
          cursor: not-allowed;
        }
      }
    `,
  ],
  template: `
    <div class="dialog-body">
      <div class="dialog-top">
        <h2 class="dialog-title">新增帳號</h2>
        <button
          type="button"
          class="close-icon-btn"
          aria-label="關閉彈窗"
          [disabled]="submitting()"
          (click)="cancel()"
        >
          <app-svg-icon name="close" [size]="18" />
        </button>
      </div>
      <p class="dialog-subtitle">建立新的管理員（ADMIN）或一般使用者（USER）帳號</p>

      @if (errorMessage(); as error) {
        <div class="alert-error" role="alert">
          <app-svg-icon name="alert" [size]="16" />
          <span>{{ error }}</span>
        </div>
      }

      <form [formGroup]="form" (ngSubmit)="onSubmit()" class="user-form" id="create-user-form" novalidate>
        <mat-form-field appearance="outline" class="full-width">
          <mat-label>使用者姓名</mat-label>
          <input matInput type="text" formControlName="name" placeholder="例如：王小明" />
          @if (
            (form.controls.name.hasError('required') ||
              form.controls.name.hasError('whitespace')) &&
            form.controls.name.touched
          ) {
            <mat-error>請輸入使用者姓名</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline" class="full-width">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" placeholder="user@blog.com" />
          @if (form.controls.email.hasError('required') && form.controls.email.touched) {
            <mat-error>請輸入 Email</mat-error>
          }
          @if (form.controls.email.hasError('email') && form.controls.email.touched) {
            <mat-error>請輸入正確的 Email 格式</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline" class="full-width">
          <mat-label>登入密碼</mat-label>
          <input
            matInput
            [type]="hidePassword() ? 'password' : 'text'"
            formControlName="password"
            placeholder="至少 6 個字元"
          />
          <button
            mat-icon-button
            matSuffix
            type="button"
            aria-label="切換密碼顯示"
            (click)="togglePassword()"
          >
            <app-svg-icon [name]="hidePassword() ? 'eye' : 'eye-off'" [size]="16" />
          </button>
          @if (
            (form.controls.password.hasError('required') ||
              form.controls.password.hasError('whitespace')) &&
            form.controls.password.touched
          ) {
            <mat-error>請輸入密碼</mat-error>
          }
          @if (
            !form.controls.password.hasError('whitespace') &&
            form.controls.password.hasError('minlength') &&
            form.controls.password.touched
          ) {
            <mat-error>密碼長度至少需 6 個字元</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline" class="full-width">
          <mat-label>帳號角色</mat-label>
          <mat-select formControlName="role">
            <mat-option value="USER">一般使用者 (USER) — 可新增、編輯與刪除自己的文章</mat-option>
            <mat-option value="ADMIN">管理員 (ADMIN) — 可管理帳號、檢視與下架已發佈文章</mat-option>
          </mat-select>
        </mat-form-field>
      </form>
    </div>

    <div class="dialog-actions">
      <button type="button" class="cancel-btn" [disabled]="submitting()" (click)="cancel()">
        取消
      </button>
      <button
        type="submit"
        form="create-user-form"
        class="submit-btn"
        [disabled]="submitting()"
      >
        @if (submitting()) {
          <mat-spinner diameter="15" />
          <span>建立中...</span>
        } @else {
          <span>確認建立</span>
        }
      </button>
    </div>
  `,
})
export class CreateUserDialogComponent {
  private readonly fb = inject(FormBuilder);
  private readonly userService = inject(UserService);
  private readonly notification = inject(NotificationService);
  private readonly dialogRef = inject(MatDialogRef<CreateUserDialogComponent>);

  readonly hidePassword = signal(true);
  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, noWhitespaceValidator, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    password: [
      '',
      [Validators.required, noWhitespaceValidator, Validators.minLength(6), Validators.maxLength(100)],
    ],
    role: this.fb.nonNullable.control<UserRole>('USER', [Validators.required]),
  });

  togglePassword(): void {
    this.hidePassword.update((v) => !v);
  }

  cancel(): void {
    this.dialogRef.close(null);
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

    const raw = this.form.getRawValue();
    this.userService
      .createUser({
        ...raw,
        name: raw.name.trim(),
        email: raw.email.trim(),
      })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (created) => {
          const roleText = created.role === 'ADMIN' ? '管理員' : '一般使用者';
          this.notification.success(`已建立${roleText}帳號：${created.email}`);
          this.dialogRef.close(created);
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse) {
            const apiError = err.error as Partial<ErrorResponse> | null;
            this.errorMessage.set(apiError?.message || '建立帳號失敗，請確認欄位內容');
          } else {
            this.errorMessage.set('建立帳號時發生未預期錯誤');
          }
        },
      });
  }
}
