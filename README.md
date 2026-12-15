# Blog Admin System（前後端整合實作）

部落格後台管理系統，採用 Angular 22 + Spring Boot 3 前後端分離架構，整合 Spring Security、JWT + Caffeine Cache 30 分鐘滑動過期機制、自訂 `@Role` AOP 角色權限控管，以及 PostgreSQL 測試資料自動初始化。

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

## 登入測試帳號（系統啟動時自動初始化）

系統啟動後 `DataInitializer` 會冪等檢查資料庫，並透過與 `POST /api/users` 相同的 `UserService.registerAccount()` 流程建立以下 3 組測試帳號與 **25 篇範例文章**：

| 角色 | 姓名 | Email | 密碼 | 權限說明 |
| --- | --- | --- | --- | --- |
| `ADMIN`（管理員） | 系統管理員 | `admin@blog.com` | `Admin123!` | 可檢視、新增、編輯、刪除**全部文章**；可存取「帳號管理」頁並新增 `ADMIN` / `EDITOR` 帳號 |
| `EDITOR`（編輯者） | 林怡君（編輯） | `editor1@blog.com` | `Editor123!` | 可檢視全部文章、新增文章、僅能編輯／刪除**自己建立的文章**；不可存取帳號管理功能 |
| `EDITOR`（編輯者） | 陳志豪（編輯） | `editor2@blog.com` | `Editor123!` | 同上（方便驗證跨編輯者文章權限隔離） |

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

停止並清除容器：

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

   後端預設監聽 `http://localhost:8080`，啟動後會自動建表並初始化 3 組測試帳號與 25 篇範例文章。

3. **啟動 Angular 前端**：

   ```bash
   cd frontend
   npm install
   npm start
   ```

   前端預設監聽 `http://localhost:4200`。

---

## API 文件與端點清單

啟動後端後可透過以下網址開啟互動式 API 文件：
- **Swagger UI**：`http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON**：`http://localhost:8080/v3/api-docs`

> 於 Swagger UI 測試受保護 API 時，先呼叫 `POST /api/auth/login` 取得 `token`，再點擊右上角 **Authorize** 貼上 Token 即可。

### 端點總覽

| Method | Path | Controller `@Role` | 說明 |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | 公開 | 驗證 Email / Password，於 Caffeine 建立 30 分鐘滑動 Session 並回傳 JWT |
| `GET` | `/api/auth/me` | `ADMIN`, `EDITOR` | 取得目前登入者資訊並刷新 Token TTL |
| `POST` | `/api/auth/logout` | `ADMIN`, `EDITOR` | 立即清除 Caffeine 內對應的 Session Key |
| `GET` | `/api/users` | `ADMIN` | 查詢所有系統帳號 |
| `POST` | `/api/users` | `ADMIN` | 新增管理員或編輯者帳號（統一 BCrypt 加密） |
| `GET` | `/api/articles` | `ADMIN`, `EDITOR` | 分頁查詢文章（支援 `title` 模糊搜尋、`status` 篩選、`page`、`size`） |
| `GET` | `/api/articles/tags` | `ADMIN`, `EDITOR` | 取得資料庫內所有既有不重複標籤清單（供前端自動補全建議） |
| `GET` | `/api/articles/{id}` | `ADMIN`, `EDITOR` | 取得單篇文章詳情 |
| `POST` | `/api/articles` | `ADMIN`, `EDITOR` | 新增文章（作者自動綁定目前登入者） |
| `PUT` | `/api/articles/{id}` | `ADMIN`, `EDITOR` | 編輯文章（`EDITOR` 編輯他人文章回傳 `403`） |
| `DELETE` | `/api/articles/{id}` | `ADMIN`, `EDITOR` | 刪除文章（`EDITOR` 刪除他人文章回傳 `403`） |

---

## 核心架構與設計重點

### 後端設計
1. **JWT + Caffeine Cache 30 分鐘滑動過期（Sliding TTL）**：
   - 登入成功後產生唯一不透明鍵 `auth:session:<uuid>`，以 `cacheKey -> userId` 存入配置為 `expireAfterAccess(30, MINUTES)` 的 Caffeine Cache。
   - JWT（`HS256`）的 `sub` 僅封裝 `cacheKey`，不直接暴露資料庫使用者 ID 或敏感資訊。
   - 每次通過 `JwtAuthenticationFilter` 驗證並存取快取（Retouch）時，Caffeine 自動將該 Session 的 TTL 重新刷新為 30 分鐘；登出時則立即清除快取讓 JWT 失效。
2. **Controller 層 `@Role` 宣告式權限控管**：
   - 自訂 `@Role(UserRole[])` 註解搭配 Spring AOP（`RoleAuthorizationAspect`），攔截 Controller 類別或方法並檢核 `SecurityContext` 角色；不符合者拋出 `AccessDeniedException` 並統一回傳 `403 Forbidden`。
3. **統一帳號註冊流程**：
   - 系統初始化預設管理員／編輯者與 `POST /api/users` 共用 `UserService.registerAccount()`，確保 Email 唯一檢查與 BCrypt 密碼雜湊完全一致。
4. **統一錯誤回應**：
   - `GlobalExceptionHandler` 搭配 `JwtAuthenticationEntryPoint`、`JwtAccessDeniedHandler` 統一輸出標準 `ErrorResponse`（含 `timestamp`、`status`、`error`、`message`、`fieldErrors`）。

### 前端設計
1. **全站 `ChangeDetectionStrategy.OnPush` + Angular Signals**：
   - 所有元件皆啟用 `OnPush` 並以 `signal()` / `computed()` 管理狀態，搭配 Standalone `loadComponent` 延遲載入路由與 `authGuard` / `adminGuard` / `guestGuard`。
2. **完整 UX 狀態回饋**：
   - **Loading 狀態**：頂部 `mat-progress-bar`、初始載入 `mat-spinner`、表單送出與刪除按鈕鎖定並顯示進度指示。
   - **錯誤提示**：`MatSnackBar` 全域提示、區塊錯誤卡片（含「重新載入」按鈕）、Reactive Form 即時欄位驗證、`401` 自動清除憑證導回登入頁。
   - **空資料引導**：以純 SVG 圖示區分「資料庫尚無文章」與「搜尋／篩選查無結果」，提供對應操作按鈕。
3. **文章表單與權限細節**：
   - 支援統一標籤輸入（Material Chips + Autocomplete）：輸入關鍵字自動建議既有標籤，無相符標籤時按 Enter 新增；編輯畫面自動預填資料並阻擋 `EDITOR` 越權編輯他人文章。
