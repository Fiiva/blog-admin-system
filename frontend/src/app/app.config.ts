import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { MatPaginatorIntl } from '@angular/material/paginator';
import { provideRouter, withNavigationErrorHandler } from '@angular/router';
import { routes } from './app.routes';
import { ZhTwPaginatorIntl } from './core/config/zh-tw-paginator-intl';
import { authInterceptor } from './core/interceptors/auth.interceptor';

const CHUNK_RELOAD_KEY = 'blog_admin_chunk_reload';

function handleChunkNavigationError(error: unknown, targetUrl: string): void {
  if (typeof window === 'undefined') {
    return;
  }

  const message =
    error instanceof Error ? `${error.name}: ${error.message}` : String(error ?? '');

  const isChunkLoadFailure =
    message.includes('Failed to fetch dynamically imported module') ||
    message.includes('Importing a module script failed') ||
    message.includes('is not a valid JavaScript MIME type') ||
    message.includes('ChunkLoadError') ||
    message.includes('Loading chunk');

  if (!isChunkLoadFailure) {
    return;
  }

  try {
    const raw = sessionStorage.getItem(CHUNK_RELOAD_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as { url?: string; ts?: number };
      if (parsed.url === targetUrl && parsed.ts && Date.now() - parsed.ts < 15_000) {
        return;
      }
    }
    sessionStorage.setItem(CHUNK_RELOAD_KEY, JSON.stringify({ url: targetUrl, ts: Date.now() }));
  } catch {
    // ignore storage errors
  }

  window.location.assign(targetUrl);
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(
      routes,
      withNavigationErrorHandler((navigationError) => {
        handleChunkNavigationError(navigationError.error, navigationError.url);
      })
    ),
    provideHttpClient(withInterceptors([authInterceptor])),
    { provide: MatPaginatorIntl, useClass: ZhTwPaginatorIntl },
  ],
};
