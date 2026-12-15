import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { debounceTime, filter, finalize, fromEvent, merge } from 'rxjs';
import { ErrorResponse } from '../../../core/models/api.model';
import { User, UserRole } from '../../../core/models/auth.model';
import { AuthService } from '../../../core/services/auth.service';
import { UserService } from '../../../core/services/user.service';
import { SvgIconComponent } from '../../../shared/components/svg-icon/svg-icon.component';
import { CreateUserDialogComponent } from '../create-user-dialog/create-user-dialog.component';

@Component({
  selector: 'app-user-management',
  standalone: true,
  imports: [
    DatePipe,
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
  private readonly destroyRef = inject(DestroyRef);

  readonly users = signal<User[]>([]);
  readonly roleFilter = signal<UserRole | ''>('');
  readonly loading = signal(false);
  readonly initialized = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly currentUser = this.authService.currentUser;
  readonly adminCount = computed(
    () => this.users().filter((u) => u.role === 'ADMIN').length
  );
  readonly userCount = computed(
    () => this.users().filter((u) => u.role === 'USER').length
  );
  readonly filteredUsers = computed(() => {
    const role = this.roleFilter();
    const list = this.users();
    return role ? list.filter((u) => u.role === role) : list;
  });

  ngOnInit(): void {
    merge(
      fromEvent(window, 'focus'),
      fromEvent(document, 'visibilitychange').pipe(
        filter(() => document.visibilityState === 'visible')
      )
    )
      .pipe(
        debounceTime(200),
        filter(() => document.visibilityState === 'visible' && this.dialog.openDialogs.length === 0),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe(() => {
        this.loadUsers();
      });

    this.loadUsers();
  }

  selectRole(role: UserRole | ''): void {
    this.roleFilter.set(role);
    this.loadUsers();
  }

  resetRoleFilter(): void {
    this.roleFilter.set('');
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
        }),
        takeUntilDestroyed(this.destroyRef)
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
