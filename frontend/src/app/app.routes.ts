import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard, userGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/login/login.component').then((m) => m.LoginComponent),
    title: '登入 — Blog Admin System',
  },
  {
    path: '',
    canActivate: [authGuard],
    canActivateChild: [authGuard],
    loadComponent: () =>
      import('./shared/components/admin-layout/admin-layout.component').then(
        (m) => m.AdminLayoutComponent
      ),
    children: [
      {
        path: 'articles',
        loadComponent: () =>
          import('./features/articles/article-list/article-list.component').then(
            (m) => m.ArticleListComponent
          ),
        title: '文章列表 — Blog Admin System',
      },
      {
        path: 'my-articles',
        canActivate: [userGuard],
        loadComponent: () =>
          import('./features/articles/my-articles/my-articles.component').then(
            (m) => m.MyArticlesComponent
          ),
        title: '我的文章 — Blog Admin System',
      },
      {
        path: 'articles/new',
        canActivate: [userGuard],
        loadComponent: () =>
          import('./features/articles/article-form/article-form.component').then(
            (m) => m.ArticleFormComponent
          ),
        title: '撰寫文章 — Blog Admin System',
      },
      {
        path: 'articles/:id/edit',
        canActivate: [userGuard],
        loadComponent: () =>
          import('./features/articles/article-form/article-form.component').then(
            (m) => m.ArticleFormComponent
          ),
        title: '編輯文章 — Blog Admin System',
      },
      {
        path: 'users',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/users/user-management/user-management.component').then(
            (m) => m.UserManagementComponent
          ),
        title: '帳號管理 — Blog Admin System',
      },
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'articles',
      },
    ],
  },
  {
    path: '**',
    redirectTo: 'articles',
  },
];
