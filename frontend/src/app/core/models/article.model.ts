export type ArticleStatus = 'draft' | 'published' | 'takedown';
export type EditableArticleStatus = 'draft' | 'published';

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
  lastEditedAt: string | null;
  edited: boolean;
  takedownAt: string | null;
}

export interface ArticleRequest {
  title: string;
  content: string;
  tags: string[];
  status: EditableArticleStatus;
}

export interface ArticleQuery {
  title?: string;
  status?: ArticleStatus | '';
  page: number;
  size: number;
}

export interface MyArticleSummary {
  total: number;
  published: number;
  draft: number;
  takedown: number;
}

export interface AdminArticleSummary {
  total: number;
  published: number;
  takedown: number;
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
