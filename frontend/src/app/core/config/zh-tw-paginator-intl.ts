import { Injectable } from '@angular/core';
import { MatPaginatorIntl } from '@angular/material/paginator';

@Injectable()
export class ZhTwPaginatorIntl extends MatPaginatorIntl {
  override itemsPerPageLabel = '每頁筆數：';
  override nextPageLabel = '下一頁';
  override previousPageLabel = '上一頁';
  override firstPageLabel = '第一頁';
  override lastPageLabel = '最後一頁';

  override getRangeLabel = (page: number, pageSize: number, length: number): string => {
    if (length === 0 || pageSize === 0) {
      return `第 0 筆，共 ${length} 筆`;
    }
    const startIndex = page * pageSize;
    const endIndex = Math.min(startIndex + pageSize, length);
    return `第 ${startIndex + 1} - ${endIndex} 筆，共 ${length} 筆`;
  };
}
