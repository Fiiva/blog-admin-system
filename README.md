# Blog Admin System（前後端整合專案）

部落格後台管理系統，採用前後端分離架構，提供使用者登入、文章列表（含標題搜尋、分頁、刪除確認）以及文章新增／編輯功能。

---

## 開發框架與工具版本

| 類別 | 技術 / 工具 | 版本 |
| --- | --- | --- |
| 前端框架 | Angular (Standalone Components + Reactive Forms) | 22.3.x |
| 前端 UI 元件庫 | Angular Material + SCSS | 22.3.x |
| 前端開發環境 | Node.js / npm / TypeScript | Node 24.x / npm 11.x / TS 6.0 |
| 後端框架 | Spring Boot (Web, Data JPA, Validation) | 3.4.5 |
| 後端開發環境 | Java (OpenJDK) / Maven | Java 17 / Maven 3.9.x |
| 資料庫 | PostgreSQL | 16 (Alpine) |
| API 文件 | Springdoc OpenAPI (Swagger UI) | 2.8.6 |
| 容器化部署 | Docker / Docker Compose | Docker Compose v2 |

---

## 專案資料夾結構

```text
blog-admin-system/
├── docker-compose.yml              # PostgreSQL + Backend + Frontend 容器編排
├── README.md                       # 專案說明文件
├── .gitignore
├── backend/                        # Spring Boot 3 後端專案
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       └── main/
│           ├── java/com/neutec/blogadmin/
│           │   ├── BlogAdminApplication.java
│           │   ├── config/         # CORS、OpenAPI (Swagger)、初始化資料設定
│           │   ├── controller/     # REST API 控制器 (Auth / Article)
│           │   ├── dto/
│           │   │   ├── request/    # 請求 DTO 與欄位驗證
│           │   │   └── response/   # 回應 DTO 與統一分頁格式
│           │   ├── entity/         # JPA 資料表實體
│           │   ├── exception/      # 自訂例外與全域例外處理
│           │   ├── repository/     # Spring Data JPA Repository
│           │   └── service/        # 商業邏輯層
│           └── resources/
│               ├── application.yml
│               └── application-docker.yml
└── frontend/                       # Angular 前端專案
    ├── Dockerfile
    ├── nginx.conf                  # 正式環境靜態檔案與 /api 反向代理
    ├── angular.json
    ├── package.json
    └── src/
        ├── environments/           # 環境設定 (development / production)
        └── app/
            ├── core/
            │   ├── guards/         # 路由守衛 (登入驗證)
            │   ├── interceptors/   # HTTP 錯誤處理攔截器
            │   ├── models/         # TypeScript 介面與型別定義
            │   └── services/       # API 呼叫與登入狀態管理服務
            ├── shared/
            │   └── components/     # 共用 UI 元件 (確認對話框、導覽列等)
            └── features/
                ├── auth/           # 登入頁
                └── articles/       # 文章列表與新增／編輯表單
```

---

## 建置與執行方式

### 方式一：使用 Docker Compose 一鍵啟動（推薦）

於專案根目錄執行：

```bash
docker compose up --build
```

啟動完成後可存取以下服務：

- 前端畫面：`http://localhost:4200`
- 後端 API：`http://localhost:8080/api`
- Swagger UI：`http://localhost:8080/swagger-ui.html`

停止並移除容器：

```bash
docker compose down
```

### 方式二：本地開發模式

1. **啟動 PostgreSQL 資料庫**（可僅啟動 Docker 中的 PostgreSQL）：

   ```bash
   docker compose up -d postgres
   ```

2. **啟動 Spring Boot 後端**：

   ```bash
   cd backend
   mvn spring-boot:run
   ```

   後端預設監聽於 `http://localhost:8080`。

3. **啟動 Angular 前端**：

   ```bash
   cd frontend
   npm install
   npm start
   ```

   前端預設監聽於 `http://localhost:4200`。

---

## API 文件

後端整合 Springdoc OpenAPI，啟動後可透過瀏覽器檢視與測試 API：

- Swagger UI：`http://localhost:8080/swagger-ui.html`
- OpenAPI JSON：`http://localhost:8080/v3/api-docs`

---

## 登入測試帳號

> 後端登入與初始化資料實作完成後，將於此處補充預設測試帳號與密碼。

---

## 系統設計重點

- **分層架構**：後端遵循 `Controller -> Service -> Repository -> Entity` 分層，並搭配 `DTO` 與 `GlobalExceptionHandler` 處理參數驗證與錯誤回應；前端依職責拆分為 `core`、`shared`、`features` 模組。
- **環境組態分離**：後端透過 Spring Profile (`application.yml` / `application-docker.yml`) 區分本地與容器連線；前端透過 Angular `environments` 搭配 Nginx 反向代理切換 API 位址。
