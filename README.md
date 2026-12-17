# Blog Admin System（前後端整合實作）

這是一套前後端分離的部落格後台管理系統，前端採用 Angular 22，後端採用 Spring Boot 3 與 PostgreSQL。系統包含 JWT 搭配 Caffeine Cache 的 30 分鐘滑動過期驗證、自訂 `@Role` AOP 權限控管、文章編輯與下架審核紀錄，以及啟動時自動初始化的測試資料。

---

## 開發框架與工具版本

| 類別 | 技術 / 工具 | 版本 |
| --- | --- | --- |
| 前端框架 | Angular（Standalone Components、Signals、`OnPush`、Reactive Forms） | 22.3.x |
| 前端 UI 元件庫 | Angular Material + SCSS + 內嵌 SVG 圖示系統 | 22.3.x |
| 前端開發環境 | Node.js / npm / TypeScript | Node 24.x / npm 11.x / TS 6.0 |
| 後端框架 | Spring Boot（Web、Security、AOP、Data JPA、Validation） | 3.4.5 |
| 後端開發環境 | Java (OpenJDK) / Maven | Java 17 / Maven 3.9.x |
| 認證與快取 | JJWT + Caffeine Cache（30 分鐘滑動過期） | JJWT 0.12.6 |
| 資料庫 | PostgreSQL + Flyway Schema Migration | PostgreSQL 16 (Alpine) / Flyway 10 |
| API 文件 | Springdoc OpenAPI (Swagger UI) | 2.8.6 |
| 自動化測試與覆蓋率 | Vitest（前端）／ JUnit 5 + JaCoCo（後端） | Vitest 5.x / JaCoCo 0.8.12 |
| 容器化部署 | Docker / Docker Compose | Docker Compose v2 |

---

## 登入測試帳號與操作動線

系統啟動時，`DataInitializer` 會檢查資料庫並透過與 `POST /api/users` 相同的 `UserService.registerAccount()` 流程，建立以下 3 組測試帳號與 25 篇範例文章（涵蓋已發佈、已編輯、草稿與已下架狀態）：

| 角色 | 姓名 | Email | 密碼 | 權限範圍 |
| --- | --- | --- | --- | --- |
| `ADMIN`（管理員） | 系統管理員 | `admin@blog.com` | `Admin123!` | 管理系統帳號（依角色篩選、新增 `ADMIN` / `USER`）；於「文章列表」檢視全站已發佈與已下架文章，並對已發佈文章執行下架（記錄下架時間），無法新增、編輯或刪除文章 |
| `USER`（一般使用者） | 林怡君 | `user1@blog.com` | `User123!` | 於「文章列表」瀏覽全站所有使用者的已發佈文章；於「我的文章」新增、編輯（記錄最後編輯時間並標示「已編輯」）與刪除自己的文章；遭下架的文章僅建立者與管理員可見，建立者僅可檢視與刪除，無法重新編輯或上架 |
| `USER`（一般使用者） | 陳志豪 | `user2@blog.com` | `User123!` | 同上，可用來驗證跨使用者的可見範圍與權限隔離 |

### 各分頁職責說明

- **文章列表（`/articles`）**：
  - 一般使用者：瀏覽全站所有使用者已發佈的文章（統一唯讀檢視版面），並可由此點擊「撰寫文章」。
  - 管理員：透過頁首統計分類列切換「全部文章／已發佈／已下架」，檢視內容或執行下架操作。
- **我的文章（`/my-articles`，僅一般使用者）**：集中管理個人建立的所有文章，透過上方統計分類列快速切換「全部文章／已發佈／草稿／已下架」，並提供檢視、編輯與刪除（含確認對話框）功能。
- **帳號管理（`/users`，僅管理員）**：透過上方角色統計分類列篩選「全部帳號／管理員／一般使用者」，並可開啟彈窗新增帳號。

---

## 建置與執行方式

### 方式一：使用 Docker Compose 啟動（推薦）

於專案根目錄執行：

```bash
docker compose up --build
```

啟動完成後可開啟以下位址：

- 前端畫面：`http://localhost:4200`
- 後端 API：`http://localhost:8080/api`
- Swagger UI：`http://localhost:8080/swagger-ui.html`

停止並移除容器（如需清空測試資料庫可加上 `-v`）：

```bash
docker compose down
```

### 方式二：本地開發模式

1. 啟動 PostgreSQL 資料庫：

   ```bash
   docker compose up -d postgres
   ```

2. 啟動 Spring Boot 後端：

   ```bash
   cd backend
   mvn spring-boot:run
   ```

3. 啟動 Angular 前端：

   ```bash
   cd frontend
   npm install
   npm start
   ```

### 執行自動化測試與覆蓋率報表

後端整合測試與 JaCoCo 覆蓋率報表（涵蓋全部 API 端點正向／反向測試）：

```bash
cd backend
mvn test
```

執行完成後可開啟 `backend/target/site/jacoco/index.html` 檢視程式碼覆蓋率報表。

前端單元測試（Vitest）：

```bash
cd frontend
npm test
```

---

## API 文件與端點清單

後端啟動後，可從下列網址查看 OpenAPI 規格與互動文件：

- Swagger UI：`http://localhost:8080/swagger-ui.html`
- OpenAPI JSON：`http://localhost:8080/v3/api-docs`

### 端點總覽

| Method | Path | Controller `@Role` | 說明 |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | 公開 | 驗證 Email 與密碼，於 Caffeine 建立 30 分鐘滑動 Session 並回傳 JWT |
| `GET` | `/api/auth/me` | `ADMIN`, `USER` | 取得目前登入者資訊並刷新 Token TTL |
| `POST` | `/api/auth/logout` | `ADMIN`, `USER` | 立即移除 Caffeine 內對應的 Session Key |
| `GET` | `/api/users` | `ADMIN` | 查詢所有系統帳號 |
| `POST` | `/api/users` | `ADMIN` | 新增管理員或一般使用者帳號（統一 BCrypt 加密） |
| `GET` | `/api/articles` | `ADMIN`, `USER` | 文章列表分頁查詢（一般使用者僅見全站已發佈文章；管理員可見已發佈與已下架文章） |
| `GET` | `/api/articles/summary` | `ADMIN` | 取得管理員可見之全站文章狀態筆數統計（總數、已發佈、已下架） |
| `GET` | `/api/articles/mine` | `USER` | 分頁查詢目前登入者自己建立的所有文章（含已發佈、草稿、已下架） |
| `GET` | `/api/articles/mine/summary` | `USER` | 取得目前登入者個人文章各狀態筆數統計 |
| `GET` | `/api/articles/tags` | `ADMIN`, `USER` | 取得資料庫內所有既有不重複標籤清單（供前端自動補全使用） |
| `GET` | `/api/articles/{id}` | `ADMIN`, `USER` | 取得單篇文章詳情並檢核可見權限 |
| `POST` | `/api/articles` | `USER` | 新增文章（僅限一般使用者，狀態為 `draft` 或 `published`） |
| `PUT` | `/api/articles/{id}` | `USER` | 編輯自己的文章並寫入 `lastEditedAt`（已下架文章與他人文章回傳 `403`） |
| `DELETE` | `/api/articles/{id}` | `USER` | 刪除自己的文章（包含自己遭下架的文章；他人文章回傳 `403`） |
| `PATCH` | `/api/articles/{id}/takedown` | `ADMIN` | 將已發佈文章改為 `takedown` 並寫入 `takedownAt`（僅限管理員） |

---

## 核心架構與設計重點

### 後端設計

1. **JWT + Caffeine Cache 30 分鐘滑動過期**：
   - 登入成功後產生不透明鍵 `auth:session:<uuid>`，以 `cacheKey -> userId` 寫入設定為 `expireAfterAccess(30, MINUTES)` 的 Caffeine Cache。
   - JWT（`HS256`）的 `sub` 僅存放 `cacheKey`；每次請求通過 `JwtAuthenticationFilter` 存取快取時自動續期 30 分鐘，登出後立刻失效。
2. **Controller 層 `@Role` 權限控管與資料層過濾**：
   - 透過自訂 `@Role(UserRole[])` 註解與 Spring AOP（`RoleAuthorizationAspect`）區隔 `ADMIN` 與 `USER` 權限。
   - 查詢文章時於 `JpaSpecificationExecutor` 直接套用可見範圍條件：`GET /api/articles` 對管理員回傳 `PUBLISHED` 與 `TAKEDOWN`，對一般使用者僅回傳全站 `PUBLISHED`；個人草稿與已下架文章則由 `GET /api/articles/mine` 查詢。
   - 獨立儲存 `lastEditedAt`（最後編輯時間）與 `takedownAt`（下架時間），便於區分編輯狀態與下架紀錄。
3. **資料庫版本控管與錯誤處理**：
   - 使用 Flyway 管理資料表演進（`V1__init_schema.sql` 初始結構、`V2__refactor_roles_and_add_article_audit_fields.sql` 角色重構與審核時間欄位、`V3__add_query_indexes.sql` 查詢與統計索引），Hibernate 設定為 `ddl-auto: validate` 確保 Entity 與資料庫結構一致。
   - `DataInitializer` 與 `POST /api/users` 共用 `UserService.registerAccount()`；所有例外統一由 `GlobalExceptionHandler` 輸出標準 `ErrorResponse`。

### 前端設計

1. **效能與路由保護**：
   - 全站元件採用 `ChangeDetectionStrategy.OnPush` 搭配 Angular Signals，並以 Standalone `loadComponent` 延遲載入各功能頁面。
   - 透過 `authGuard`、`adminGuard`、`userGuard`（含 `canActivateChild`）保護路由；攔截器每次請求即時讀取 `localStorage` Token，並監聽 `storage` 事件同步多開分頁的登入狀態，遇到 `401` 或登出時自動關閉所有開啟中的彈窗。
2. **介面與互動細節**：
   - 採用暖紙極簡風格與全站內嵌 SVG 圖示。
   - 「文章列表（管理員）」、「我的文章」與「帳號管理」皆使用一致的互動式統計分類列，並在切換分類、執行操作或切回瀏覽器視窗時同步刷新統計數字。
   - 檢視文章彈窗將作者、建立時間、最後編輯時間與下架時間排列於同一行，已下架說明置於彈窗底部左側；標籤輸入整合 Material Chips 與 Autocomplete，輸入關鍵字相符時顯示既有建議，無相符時按 Enter 新增。
3. **靜態資源防快取與 Chunk 錯誤恢復**：
   - Nginx 設定對 `index.html` 停用瀏覽器快取，且 `.js`／`.css` 檔案不存在時直接回傳 `404`（不回退成 HTML）；前端 `app.config.ts` 則透過 `withNavigationErrorHandler` 在重新部署導致舊 chunk 失效時自動重新載入一次。
