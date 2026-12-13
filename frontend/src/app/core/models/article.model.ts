export type ArticleStatus = 'draft' | 'published';

export interface Article {
  id: number;
  title: string;
  content: string;
  tags: string[];
  status: ArticleStatus;
  authorId: number;
  authorName: string;
  authorEmail: string;
  createdAt: string;
  updatedAt: string;
}

export interface ArticleRequest {
  title: string;
  content: string;
  tags: string[];
  status: ArticleStatus;
}

export interface ArticleQuery {
  title?: string;
  status?: ArticleStatus | '';
  page: number;
  size: number;
}

export const PRESET_ARTICLE_TAGS: readonly string[] = [
  'Angular',
  'Spring Boot',
  'PostgreSQL',
  'Docker',
  'DevOps',
  'UI/UX',
  'TypeScript',
  'Security',
  'Architecture',
] as const;
