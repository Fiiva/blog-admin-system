import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { finalize } from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import { User } from '../../../core/models/auth.model';
import { AuthService } from '../../../core/services/auth.service';
import { UserService } from '../../../core/services/user.service';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';
import { CreateUserDialogComponent } from '../create-user-dialog/create-user-dialog.component';

@Component({
  selector: 'app-user-management',
  standalone: true,
  imports: [
    DatePipe,
    MatButtonModule,
    MatTableModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
    SvgIconComponent,
  ],
  templateUrl: './user-management.component.html',
  styleUrl: './user-management.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UserManagementComponent implements OnInit {
  private readonly userService = inject(UserService);
  private readonly authService = inject(AuthService);
  private readonly dialog = inject(MatDialog);

  readonly displayedColumns: readonly string[] = ['name', 'email', 'role', 'createdAt'];

  readonly users = signal<User[]>([]);
  readonly loading = signal(false);
  readonly initialized = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly currentUser = this.authService.currentUser;
  readonly adminCount = computed(
    () => this.users().filter((u) => u.role === 'ADMIN').length
  );
  readonly editorCount = computed(
    () => this.users().filter((u) => u.role === 'EDITOR').length
  );

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.userService
      .getUsers()
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.initialized.set(true);
        })
      )
      .subscribe({
        next: (list) => {
          this.users.set(list);
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse) {
            const apiError = err.error as Partial<ErrorResponse> | null;
            this.errorMessage.set(apiError?.message || '載入帳號列表失敗，請重試');
          } else {
            this.errorMessage.set('載入帳號列表時發生未預期錯誤');
          }
        },
      });
  }

  openCreateDialog(): void {
    const ref = this.dialog.open(CreateUserDialogComponent, {
      width: '460px',
      maxWidth: '94vw',
      disableClose: true,
    });

    ref.afterClosed().subscribe((created: User | null | undefined) => {
      if (created) {
        this.loadUsers();
      }
    });
  }

  isSelf(user: User): boolean {
    return this.currentUser()?.id === user.id;
  }
}
