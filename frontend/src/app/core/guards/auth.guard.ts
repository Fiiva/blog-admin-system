import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';

export const authGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const notification = inject(NotificationService);
  const router = inject(Router);

  const wasAuthenticated = authService.isAuthenticated();
  if (authService.syncSessionFromStorage()) {
    return true;
  }

  if (wasAuthenticated) {
    notification.error('登入憑證已失效或遺失，請重新登入');
  }
  return router.createUrlTree(['/login']);
};

export const guestGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.syncSessionFromStorage()) {
    return true;
  }

  return router.createUrlTree(['/articles']);
};

export const adminGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const notification = inject(NotificationService);
  const router = inject(Router);

  const wasAuthenticated = authService.isAuthenticated();
  if (!authService.syncSessionFromStorage()) {
    if (wasAuthenticated) {
      notification.error('登入憑證已失效或遺失，請重新登入');
    }
    return router.createUrlTree(['/login']);
  }

  if (authService.isAdmin()) {
    return true;
  }

  notification.error('權限不足：僅限管理員（ADMIN）進入帳號管理頁面');
  return router.createUrlTree(['/articles']);
};

export const userGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const notification = inject(NotificationService);
  const router = inject(Router);

  const wasAuthenticated = authService.isAuthenticated();
  if (!authService.syncSessionFromStorage()) {
    if (wasAuthenticated) {
      notification.error('登入憑證已失效或遺失，請重新登入');
    }
    return router.createUrlTree(['/login']);
  }

  if (authService.isUser()) {
    return true;
  }

  notification.error('權限不足：僅一般使用者（USER）可存取此頁面');
  return router.createUrlTree(['/articles']);
};
