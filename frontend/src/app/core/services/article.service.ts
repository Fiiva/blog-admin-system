import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse } from '../models/api.model';
import {
  AdminArticleSummary,
  Article,
  ArticleQuery,
  ArticleRequest,
  MyArticleSummary,
} from '../models/article.model';

@Injectable({ providedIn: 'root' })
export class ArticleService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/articles`;

  getArticles(query: ArticleQuery): Observable<PageResponse<Article>> {
    let params = new HttpParams()
      .set('page', String(query.page))
      .set('size', String(query.size));

    if (query.title && query.title.trim().length > 0) {
      params = params.set('title', query.title.trim());
    }
    if (query.status) {
      params = params.set('status', query.status);
    }

    return this.http.get<PageResponse<Article>>(this.baseUrl, { params });
  }

  getMyArticles(query: ArticleQuery): Observable<PageResponse<Article>> {
    let params = new HttpParams()
      .set('page', String(query.page))
      .set('size', String(query.size));

    if (query.title && query.title.trim().length > 0) {
      params = params.set('title', query.title.trim());
    }
    if (query.status) {
      params = params.set('status', query.status);
    }

    return this.http.get<PageResponse<Article>>(`${this.baseUrl}/mine`, { params });
  }

  getMySummary(): Observable<MyArticleSummary> {
    return this.http.get<MyArticleSummary>(`${this.baseUrl}/mine/summary`);
  }

  getAdminSummary(): Observable<AdminArticleSummary> {
    return this.http.get<AdminArticleSummary>(`${this.baseUrl}/summary`);
  }

  getArticleById(id: number): Observable<Article> {
    return this.http.get<Article>(`${this.baseUrl}/${id}`);
  }

  getAvailableTags(): Observable<string[]> {
    return this.http.get<string[]>(`${this.baseUrl}/tags`);
  }

  createArticle(payload: ArticleRequest): Observable<Article> {
    return this.http.post<Article>(this.baseUrl, payload);
  }

  updateArticle(id: number, payload: ArticleRequest): Observable<Article> {
    return this.http.put<Article>(`${this.baseUrl}/${id}`, payload);
  }

  deleteArticle(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  takedownArticle(id: number): Observable<Article> {
    return this.http.patch<Article>(`${this.baseUrl}/${id}/takedown`, {});
  }
}
