import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { Observable, catchError, finalize, of, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { LoginRequest, LoginResponse, User } from '../models/auth.model';
import { NotificationService } from './notification.service';

const TOKEN_STORAGE_KEY = 'blog_admin_token';
const USER_STORAGE_KEY = 'blog_admin_user';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly notification = inject(NotificationService);

  private readonly _token = signal<string | null>(this.readStoredToken());
  private readonly _user = signal<User | null>(this.readStoredUser());

  readonly token = this._token.asReadonly();
  readonly currentUser = this._user.asReadonly();
  readonly isAuthenticated = computed(() => Boolean(this._token() && this._user()));
  readonly isAdmin = computed(() => this._user()?.role === 'ADMIN');
  readonly isUser = computed(() => this._user()?.role === 'USER');

  constructor() {
    if (typeof window !== 'undefined') {
      window.addEventListener('storage', (event: StorageEvent) => {
        if (
          event.key === null ||
          event.key === TOKEN_STORAGE_KEY ||
          event.key === USER_STORAGE_KEY
        ) {
          const isValid = this.syncSessionFromStorage();
          if (!isValid && !this.router.url.startsWith('/login')) {
            this.notification.info('登入狀態已於其他分頁變更，請重新登入');
            void this.router.navigate(['/login']);
          } else if (isValid && this.router.url.startsWith('/login')) {
            void this.router.navigate(['/articles']);
          }
        }
      });
    }
  }

  /**
   * 即時讀取 localStorage 中的 Token，確保手動刪除或修改後立即生效。
   */
  getStoredToken(): string | null {
    return this.readStoredToken();
  }

  /**
   * 同步記憶體狀態與 localStorage；若 Token 或使用者資料已遺失則立即清除 Session。
   */
  syncSessionFromStorage(): boolean {
    const storedToken = this.readStoredToken();
    const storedUser = this.readStoredUser();

    if (!storedToken || !storedUser) {
      if (this._token() !== null || this._user() !== null) {
        this.clearSession();
      }
      return false;
    }

    if (this._token() !== storedToken) {
      this._token.set(storedToken);
    }
    const currentUser = this._user();
    if (
      !currentUser ||
      currentUser.id !== storedUser.id ||
      currentUser.role !== storedUser.role ||
      currentUser.email !== storedUser.email
    ) {
      this._user.set(storedUser);
    }
    return true;
  }

  login(payload: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${environment.apiUrl}/auth/login`, payload).pipe(
      tap((res) => {
        localStorage.setItem(TOKEN_STORAGE_KEY, res.token);
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(res.user));
        this._token.set(res.token);
        this._user.set(res.user);
      })
    );
  }

  refreshProfile(): Observable<User> {
    return this.http.get<User>(`${environment.apiUrl}/auth/me`).pipe(
      tap((user) => {
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(user));
        this._user.set(user);
      })
    );
  }

  logout(): void {
    const hasToken = Boolean(this.getStoredToken());
    if (!hasToken) {
      this.clearSession();
      void this.router.navigate(['/login']);
      return;
    }

    this.http
      .post<void>(`${environment.apiUrl}/auth/logout`, {})
      .pipe(
        catchError(() => of(void 0)),
        finalize(() => {
          this.clearSession();
          void this.router.navigate(['/login']);
        })
      )
      .subscribe();
  }

  clearSession(): void {
    this.dialog.closeAll();
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
    this._token.set(null);
    this._user.set(null);
  }

  canEditArticle(article: { authorId: number; status: string }): boolean {
    const user = this._user();
    if (!user) {
      return false;
    }
    return user.role === 'USER' && user.id === article.authorId && article.status !== 'takedown';
  }

  canDeleteArticle(article: { authorId: number }): boolean {
    const user = this._user();
    if (!user) {
      return false;
    }
    return user.role === 'USER' && user.id === article.authorId;
  }

  canTakedownArticle(article: { status: string }): boolean {
    const user = this._user();
    if (!user) {
      return false;
    }
    return user.role === 'ADMIN' && article.status === 'published';
  }

  private readStoredToken(): string | null {
    try {
      const value = localStorage.getItem(TOKEN_STORAGE_KEY);
      return value && value.trim().length > 0 ? value : null;
    } catch {
      return null;
    }
  }

  private readStoredUser(): User | null {
    try {
      const raw = localStorage.getItem(USER_STORAGE_KEY);
      if (!raw) {
        return null;
      }
      return JSON.parse(raw) as User;
    } catch {
      return null;
    }
  }
}
