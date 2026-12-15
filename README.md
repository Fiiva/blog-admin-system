# Blog Admin System（前後端整合實作）

部落格後台管理系統，採用 Angular 22 + Spring Boot 3 前後端分離架構，整合 Spring Security、JWT + Caffeine Cache 30 分鐘滑動過期機制、自訂 `@Role` AOP 角色權限控管、文章下架審核與最後編輯時間標示，以及 PostgreSQL 測試資料自動初始化。

---

## 開發框架與工具版本

| 類別 | 技術 / 工具 | 版本 |
| --- | --- | --- |
| 前端框架 | Angular（Standalone Components、Signals、`OnPush`、Reactive Forms） | 22.3.x |
| 前端 UI 元件庫 | Angular Material + SCSS + 內嵌 SVG 圖示系統 | 22.3.x |
| 前端開發環境 | Node.js / npm / TypeScript | Node 24.x / npm 11.x / TS 6.0 |
| 後端框架 | Spring Boot（Web、Security、AOP、Data JPA、Validation） | 3.4.5 |
| 後端開發環境 | Java (OpenJDK) / Maven | Java 17 / Maven 3.9.x |
| 認證與快取 | JJWT (`0.12.6`) + Caffeine Cache（30 分鐘滑動過期） | JJWT 0.12.6 |
| 資料庫 | PostgreSQL | 16 (Alpine) |
| API 文件 | Springdoc OpenAPI (Swagger UI) | 2.8.6 |
| 容器化部署 | Docker / Docker Compose | Docker Compose v2 |

---

## 登入測試帳號與角色權限（系統啟動時自動初始化）

系統啟動後 `DataInitializer` 會冪等檢查資料庫，並透過與 `POST /api/users` 相同的 `UserService.registerAccount()` 流程建立以下 3 組測試帳號與 **25 篇範例文章**（包含已發佈、已編輯、草稿與已下架範例）：

| 角色 | 姓名 | Email | 密碼 | 權限說明 |
| --- | --- | --- | --- | --- |
| `ADMIN`（管理員） | 系統管理員 | `admin@blog.com` | `Admin123!` | 可管理系統帳號（新增 `ADMIN` / `USER`）；可檢視所有「已發佈」與「已下架」文章並對已發佈文章執行「下架」（寫入下架時間），**不可新增、編輯或刪除文章** |
| `USER`（一般使用者） | 林怡君 | `user1@blog.com` | `User123!` | 可新增、編輯（寫入最後編輯時間並於頁面標示「已編輯」）與刪除自己建立的文章，並可檢視他人已發佈文章；**被下架的文章僅文章建立者與管理員可見，建立者僅可檢視與刪除（不可重新編輯上架）** |
| `USER`（一般使用者） | 陳志豪 | `user2@blog.com` | `User123!` | 同上（方便測試跨使用者可見範圍與權限隔離） |

---

## 建置與執行方式

### 方式一：使用 Docker Compose 一鍵啟動（推薦）

於專案根目錄執行：

```bash
docker compose up --build
```

啟動完成後可存取：
- 前端畫面：`http://localhost:4200`
- 後端 API：`http://localhost:8080/api`
- Swagger UI：`http://localhost:8080/swagger-ui.html`

停止並清除容器（若欲重置測試資料庫可加上 `-v`）：

```bash
docker compose down
```

### 方式二：本地開發模式

1. **啟動 PostgreSQL 資料庫**：

   ```bash
   docker compose up -d postgres
   ```

2. **啟動 Spring Boot 後端**：

   ```bash
   cd backend
   mvn spring-boot:run
   ```

3. **啟動 Angular 前端**：

   ```bash
   cd frontend
   npm install
   npm start
   ```

---

## API 文件與端點清單

啟動後端後可透過以下網址開啟互動式 API 文件：
- **Swagger UI**：`http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON**：`http://localhost:8080/v3/api-docs`

### 端點總覽

| Method | Path | Controller `@Role` | 說明 |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | 公開 | 驗證 Email / Password，於 Caffeine 建立 30 分鐘滑動 Session 並回傳 JWT |
| `GET` | `/api/auth/me` | `ADMIN`, `USER` | 取得目前登入者資訊並刷新 Token TTL |
| `POST` | `/api/auth/logout` | `ADMIN`, `USER` | 立即清除 Caffeine 內對應的 Session Key |
| `GET` | `/api/users` | `ADMIN` | 查詢所有系統帳號 |
| `POST` | `/api/users` | `ADMIN` | 新增管理員或一般使用者帳號（統一 BCrypt 加密） |
| `GET` | `/api/articles` | `ADMIN`, `USER` | 分頁查詢文章（自動依角色過濾可見範圍，支援 `title` 搜尋、`status` 篩選） |
| `GET` | `/api/articles/mine` | `USER` | 分頁查詢目前登入者自己建立的全部文章（含已發佈、草稿、已下架） |
| `GET` | `/api/articles/mine/summary` | `USER` | 取得目前登入者個人文章各狀態筆數統計摘要 |
| `GET` | `/api/articles/tags` | `ADMIN`, `USER` | 取得資料庫內所有既有不重複標籤清單（供前端自動補全建議） |
| `GET` | `/api/articles/{id}` | `ADMIN`, `USER` | 取得單篇文章詳情（檢核可見權限） |
| `POST` | `/api/articles` | `USER` | 新增文章（僅限一般使用者，狀態為 `draft` 或 `published`） |
| `PUT` | `/api/articles/{id}` | `USER` | 編輯自己的文章並寫入 `lastEditedAt`（已下架文章與他人文章回傳 `403`） |
| `DELETE` | `/api/articles/{id}` | `USER` | 刪除自己的文章（包含自己的已下架文章；他人文章回傳 `403`） |
| `PATCH` | `/api/articles/{id}/takedown` | `ADMIN` | 將已發佈文章設為 `takedown` 並寫入 `takedownAt`（僅限管理員） |

---

## 核心架構與設計重點

### 後端設計
1. **JWT + Caffeine Cache 30 分鐘滑動過期（Sliding TTL）**：
   - 登入成功後產生唯一不透明鍵 `auth:session:<uuid>`，以 `cacheKey -> userId` 存入 `expireAfterAccess(30, MINUTES)` 的 Caffeine Cache。
   - JWT（`HS256`）的 `sub` 僅封裝 `cacheKey`；每次通過 `JwtAuthenticationFilter` 存取快取（Retouch）自動續期 30 分鐘，登出立即失效。
2. **Controller 層 `@Role` 宣告式權限控管與細粒度可見性**：
   - 自訂 `@Role(UserRole[])` 註解搭配 Spring AOP（`RoleAuthorizationAspect`）控管 `ADMIN` 與 `USER` 權限邊界。
   - 文章查詢透過 `JpaSpecificationExecutor` 於資料庫層即強制過濾可見範圍：`ADMIN` 僅見 `PUBLISHED` / `TAKEDOWN`，`USER` 見本人全部文章與他人 `PUBLISHED` 文章。
   - 獨立記錄 `lastEditedAt`（最後編輯時間）與 `takedownAt`（下架時間），區分文章是否被編輯過與何時下架。
3. **統一帳號註冊流程與錯誤回應**：
   - `DataInitializer` 與 `POST /api/users` 共用 `UserService.registerAccount()`；`GlobalExceptionHandler` 統一輸出標準 `ErrorResponse`。

### 前端設計
1. **全站 `ChangeDetectionStrategy.OnPush` + Angular Signals**：
   - 搭配 Standalone `loadComponent` 延遲載入、`authGuard` / `adminGuard` / `userGuard`（含 `canActivateChild`）、即時讀取 `localStorage` 與跨分頁 `storage` 事件同步。
2. **完整 UX 狀態與文章審核介面**：
   - 提供文章詳情檢視彈窗（含「已編輯」標示、最後編輯時間、下架時間警示）、統一標籤自動補全輸入（Material Chips + Autocomplete，無相符時按 Enter 新增）、Loading／錯誤重試／SVG 空狀態引導。
