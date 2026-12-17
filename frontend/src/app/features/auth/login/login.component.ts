import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';

interface DemoAccount {
  label: string;
  roleLabel: string;
  email: string;
  password: string;
  isAdmin: boolean;
}

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatProgressSpinnerModule,
    SvgIconComponent,
  ],
  templateUrl: './login.component.html',
  styleUrl: './login.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly notification = inject(NotificationService);
  private readonly router = inject(Router);

  readonly hidePassword = signal(true);
  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly demoAccounts: readonly DemoAccount[] = [
    {
      label: '系統管理員',
      roleLabel: 'ADMIN',
      email: 'admin@blog.com',
      password: 'Admin123!',
      isAdmin: true,
    },
    {
      label: '一般使用者 1（林怡君）',
      roleLabel: 'USER',
      email: 'user1@blog.com',
      password: 'User123!',
      isAdmin: false,
    },
    {
      label: '一般使用者 2（陳志豪）',
      roleLabel: 'USER',
      email: 'user2@blog.com',
      password: 'User123!',
      isAdmin: false,
    },
  ];

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  togglePasswordVisibility(): void {
    this.hidePassword.update((v) => !v);
  }

  fillDemoAccount(account: DemoAccount): void {
    this.form.setValue({
      email: account.email,
      password: account.password,
    });
    this.errorMessage.set(null);
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

    const raw = this.form.getRawValue();
    this.authService
      .login({
        email: raw.email.trim(),
        password: raw.password,
      })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (res) => {
          const roleText = res.user.role === 'ADMIN' ? '管理員' : '一般使用者';
          this.notification.success(`歡迎回來，${res.user.name}（${roleText}）`);
          void this.router.navigate(['/articles']);
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse) {
            const apiError = err.error as Partial<ErrorResponse> | null;
            this.errorMessage.set(
              apiError?.message ||
                (err.status === 0
                  ? '無法連線至後端伺服器，請確認後端是否已啟動'
                  : '登入失敗，請檢查您的 Email 與密碼')
            );
          } else {
            this.errorMessage.set('登入時發生未預期錯誤，請稍後再試');
          }
        },
      });
  }
}
