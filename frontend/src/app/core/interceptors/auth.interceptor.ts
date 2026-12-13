import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { ErrorResponse } from '../models/api.model';
import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const notification = inject(NotificationService);
  const router = inject(Router);

  const isLoginEndpoint = req.url.includes('/auth/login');
  const isLogoutEndpoint = req.url.includes('/auth/logout');
  const token = authService.token();

  const authReq =
    token && !isLoginEndpoint
      ? req.clone({
          setHeaders: {
            Authorization: `Bearer ${token}`,
          },
        })
      : req;

  return next(authReq).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse) {
        const apiError = err.error as Partial<ErrorResponse> | null;

        if (err.status === 0) {
          notification.error('無法連線至後端伺服器，請確認服務是否正常運作');
        } else if (err.status === 401 && !isLoginEndpoint && !isLogoutEndpoint) {
          if (authService.isAuthenticated()) {
            authService.clearSession();
            notification.error(apiError?.message || '登入狀態已過期，請重新登入');
            void router.navigate(['/login']);
          }
        } else if (err.status === 403) {
          notification.error(apiError?.message || '權限不足，無法執行此操作');
        }
      }

      return throwError(() => err);
    })
  );
};
