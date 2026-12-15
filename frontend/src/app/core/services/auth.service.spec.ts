import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { environment } from '../../../environments/environment';
import { LoginResponse } from '../models/auth.model';
import { AuthService } from './auth.service';
import { NotificationService } from './notification.service';

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;
  let dialogSpy: { closeAll: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    localStorage.clear();
    dialogSpy = { closeAll: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: MatDialog, useValue: dialogSpy },
        {
          provide: NotificationService,
          useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn() },
        },
      ],
    });

    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('stores token and user in localStorage on login and updates role signals', () => {
    const mockResponse: LoginResponse = {
      token: 'jwt-test-token',
      tokenType: 'Bearer',
      expiresIn: 1800,
      user: {
        id: 2,
        name: '林怡君',
        email: 'user1@blog.com',
        role: 'USER',
        createdAt: '2026-12-01T10:00:00',
      },
    };

    service.login({ email: 'user1@blog.com', password: 'User123!' }).subscribe((res) => {
      expect(res.token).toBe('jwt-test-token');
    });

    const req = httpMock.expectOne(`${environment.apiUrl}/auth/login`);
    expect(req.request.method).toBe('POST');
    req.flush(mockResponse);

    expect(service.isAuthenticated()).toBe(true);
    expect(service.isUser()).toBe(true);
    expect(service.isAdmin()).toBe(false);
    expect(service.getStoredToken()).toBe('jwt-test-token');
  });

  it('clears in-memory session and closes dialogs when localStorage token is removed', () => {
    localStorage.setItem('blog_admin_token', 'jwt-test-token');
    localStorage.setItem(
      'blog_admin_user',
      JSON.stringify({
        id: 1,
        name: '系統管理員',
        email: 'admin@blog.com',
        role: 'ADMIN',
        createdAt: '2026-12-01T10:00:00',
      })
    );
    expect(service.syncSessionFromStorage()).toBe(true);
    expect(service.isAdmin()).toBe(true);

    localStorage.removeItem('blog_admin_token');

    expect(service.syncSessionFromStorage()).toBe(false);
    expect(service.isAuthenticated()).toBe(false);
    expect(dialogSpy.closeAll).toHaveBeenCalledTimes(1);
  });

  it('enforces article permission rules for USER and ADMIN roles', () => {
    localStorage.setItem('blog_admin_token', 'user-token');
    localStorage.setItem(
      'blog_admin_user',
      JSON.stringify({
        id: 2,
        name: '林怡君',
        email: 'user1@blog.com',
        role: 'USER',
        createdAt: '2026-12-01T10:00:00',
      })
    );
    service.syncSessionFromStorage();

    expect(service.canEditArticle({ authorId: 2, status: 'published' })).toBe(true);
    expect(service.canEditArticle({ authorId: 2, status: 'takedown' })).toBe(false);
    expect(service.canEditArticle({ authorId: 3, status: 'published' })).toBe(false);
    expect(service.canDeleteArticle({ authorId: 2 })).toBe(true);
    expect(service.canDeleteArticle({ authorId: 3 })).toBe(false);
    expect(service.canTakedownArticle({ status: 'published' })).toBe(false);

    localStorage.setItem(
      'blog_admin_user',
      JSON.stringify({
        id: 1,
        name: '系統管理員',
        email: 'admin@blog.com',
        role: 'ADMIN',
        createdAt: '2026-12-01T10:00:00',
      })
    );
    service.syncSessionFromStorage();

    expect(service.canTakedownArticle({ status: 'published' })).toBe(true);
    expect(service.canTakedownArticle({ status: 'takedown' })).toBe(false);
    expect(service.canEditArticle({ authorId: 1, status: 'published' })).toBe(false);
    expect(service.canDeleteArticle({ authorId: 1 })).toBe(false);
  });
});
