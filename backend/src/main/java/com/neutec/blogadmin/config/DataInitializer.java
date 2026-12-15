package com.neutec.blogadmin.config;

import com.neutec.blogadmin.dto.request.CreateUserRequest;
import com.neutec.blogadmin.entity.Article;
import com.neutec.blogadmin.entity.ArticleStatus;
import com.neutec.blogadmin.entity.User;
import com.neutec.blogadmin.entity.UserRole;
import com.neutec.blogadmin.repository.ArticleRepository;
import com.neutec.blogadmin.repository.UserRepository;
import com.neutec.blogadmin.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 系統啟動時執行相容遷移並冪等建立預設測試帳號與範例文章。
 * 所有預設帳號皆透過 UserService.registerAccount() 建立，確保密碼加密流程完全一致。
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final UserService userService;
    private final JdbcTemplate jdbcTemplate;

    public DataInitializer(
            UserRepository userRepository,
            ArticleRepository articleRepository,
            UserService userService,
            JdbcTemplate jdbcTemplate) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.userService = userService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        migrateLegacyEnumConstraintsAndRoles();

        ensureAccount("系統管理員", "admin@blog.com", "Admin123!", UserRole.ADMIN);
        User user1 = ensureAccount("林怡君", "user1@blog.com", "User123!", UserRole.USER);
        User user2 = ensureAccount("陳志豪", "user2@blog.com", "User123!", UserRole.USER);

        migrateLegacyArticleOwnership(user1, user2);

        if (articleRepository.count() == 0) {
            seedArticles(List.of(user1, user2));
            log.info("已初始化 25 篇範例文章至資料庫");
        }
    }

    private void migrateLegacyArticleOwnership(User user1, User user2) {
        // 1. 將舊版 editor1@blog.com / editor2@blog.com 的文章移轉至新版 user1 / user2 並清除重複舊帳號
        reassignAndRemoveLegacyAccount("editor1@blog.com", user1);
        reassignAndRemoveLegacyAccount("editor2@blog.com", user2);

        // 2. 確保系統中不存在由 ADMIN 建立的文章，將舊資料中掛在 ADMIN 名下的文章分配給 user1 / user2
        int movedEven = jdbcTemplate.update(
                "UPDATE articles SET author_id = ? WHERE MOD(id, 2) = 0 AND author_id IN (SELECT id FROM users WHERE role = 'ADMIN')",
                user1.getId());
        int movedOdd = jdbcTemplate.update(
                "UPDATE articles SET author_id = ? WHERE MOD(id, 2) <> 0 AND author_id IN (SELECT id FROM users WHERE role = 'ADMIN')",
                user2.getId());
        if (movedEven + movedOdd > 0) {
            log.info("已將舊資料中 {} 筆掛在管理員名下的文章重新指派給一般使用者", movedEven + movedOdd);
        }
    }

    private void reassignAndRemoveLegacyAccount(String legacyEmail, User targetUser) {
        userRepository.findByEmailIgnoreCase(legacyEmail).ifPresent(legacy -> {
            int moved = jdbcTemplate.update(
                    "UPDATE articles SET author_id = ? WHERE author_id = ?",
                    targetUser.getId(),
                    legacy.getId());
            userRepository.delete(legacy);
            log.info("已將舊帳號 {} 的 {} 篇文章移轉至 {} 並移除重複舊帳號", legacyEmail, moved, targetUser.getEmail());
        });
    }

    private void migrateLegacyEnumConstraintsAndRoles() {
        try {
            jdbcTemplate.execute("ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check");
            jdbcTemplate.execute("ALTER TABLE articles DROP CONSTRAINT IF EXISTS articles_status_check");
            int updated = jdbcTemplate.update("UPDATE users SET role = 'USER' WHERE role = 'EDITOR'");
            if (updated > 0) {
                log.info("已將既有 {} 筆 EDITOR 帳號自動升級為 USER 角色", updated);
            }
        } catch (Exception ex) {
            log.debug("略過舊有約束遷移檢查: {}", ex.getMessage());
        }
    }

    private User ensureAccount(String name, String email, String rawPassword, UserRole role) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseGet(() -> {
                    log.info("透過統一註冊流程建立預設帳號: {} ({})", email, role);
                    return userService.registerAccount(CreateUserRequest.builder()
                            .name(name)
                            .email(email)
                            .password(rawPassword)
                            .role(role)
                            .build());
                });
    }

    private void seedArticles(List<User> authors) {
        record SeedSpec(
                String title,
                String content,
                List<String> tags,
                ArticleStatus status,
                int authorIdx,
                boolean edited
        ) {}

        List<SeedSpec> specs = List.of(
                new SeedSpec("Angular Signals 與 OnPush 效能最佳化實戰",
                        "介紹如何在 Angular 專案中全面導入 ChangeDetectionStrategy.OnPush，並搭配 signal() 與 computed() 減少不必要的變更偵測，顯著提升大型後台系統的渲染流暢度。",
                        List.of("Angular", "TypeScript"), ArticleStatus.PUBLISHED, 0, true),
                new SeedSpec("Spring Boot 3 整合 Spring Security 與 JWT 驗證架構",
                        "說明無狀態 RESTful API 的驗證設計：如何透過 OncePerRequestFilter 驗證 Bearer Token，並結合 Caffeine Cache 實現 30 分鐘滑動過期（Sliding TTL）與主動登出機制。",
                        List.of("Spring Boot", "Security"), ArticleStatus.PUBLISHED, 1, false),
                new SeedSpec("PostgreSQL 索引調校與分頁查詢效能分析",
                        "深入比較 B-Tree 與 GIN 索引在不同查詢場景下的表現，並整理使用 Spring Data JPA Pageable 與 EntityGraph 避免 N+1 查詢的實務技巧。",
                        List.of("PostgreSQL", "Spring Boot"), ArticleStatus.PUBLISHED, 0, false),
                new SeedSpec("Docker Compose 多容器本地開發環境建置指南",
                        "透過 multi-stage Dockerfile 縮小前端 Nginx 與後端 JRE 映像檔體積，搭配 healthcheck 確保後端於 PostgreSQL 就緒後再啟動。",
                        List.of("Docker", "DevOps"), ArticleStatus.PUBLISHED, 1, true),
                new SeedSpec("Angular Reactive Forms 複雜表單驗證設計模式",
                        "從同步驗證器、自訂跨欄位驗證到動態複選清單與 Chips 標籤元件，建立具備良好錯誤提示與高可維護性的表單架構。",
                        List.of("Angular", "UI/UX"), ArticleStatus.PUBLISHED, 0, false),
                new SeedSpec("使用 Spring AOP 打造宣告式 @Role 權限控管",
                        "探討如何以自訂註解搭配 @Aspect 切面集中處理 Controller 層的角色權限判斷，兼顧程式碼可讀性與集中化例外回應。",
                        List.of("Spring Boot", "Security"), ArticleStatus.PUBLISHED, 1, false),
                new SeedSpec("RESTful API 統一錯誤回應格式與驗證設計",
                        "整理 GlobalExceptionHandler 處理 Bean Validation、資源不存在、重複衝突與權限不足等場景的最佳實踐，讓前端能精準呈現錯誤訊息。",
                        List.of("Spring Boot", "Architecture"), ArticleStatus.PUBLISHED, 0, false),
                new SeedSpec("後台介面設計原則：Loading、錯誤與空資料狀態",
                        "探討企業級後台常被忽略的 UX 細節：如何設計不閃爍的進度指示、提供可重試的錯誤提示卡片，以及區分無資料與搜尋無結果的引導畫面。",
                        List.of("UI/UX", "Angular"), ArticleStatus.PUBLISHED, 1, false),
                new SeedSpec("Caffeine Cache 滑動過期與記憶體上限設定建議",
                        "比較 expireAfterWrite 與 expireAfterAccess 的行為差異，說明在單體或中小型服務中如何安全使用 Caffeine 取代輕量 Session 儲存。",
                        List.of("Spring Boot", "Performance"), ArticleStatus.PUBLISHED, 0, true),
                new SeedSpec("Angular Standalone Components 延遲載入路由實作",
                        "介紹現代 Angular 應用不再依賴 NgModule 後，如何利用 loadComponent 與 Functional Guards 簡化路由設定與切分 bundle。",
                        List.of("Angular", "TypeScript"), ArticleStatus.PUBLISHED, 1, false),
                new SeedSpec("Springdoc OpenAPI 與 Swagger UI 權限整合設定",
                        "設定 OpenAPI BearerAuth SecurityScheme，讓開發與測試團隊能直接在瀏覽器內注入 JWT 驗證所有受保護端點。",
                        List.of("Spring Boot", "DevOps"), ArticleStatus.PUBLISHED, 0, false),
                new SeedSpec("草稿：PostgreSQL 交易隔離等級與併發控制筆記",
                        "針對 Read Committed 與 Repeatable Read 隔離等級進行案例整理，幫助後端工程師避免資料覆寫與幻讀問題。",
                        List.of("PostgreSQL", "Architecture"), ArticleStatus.DRAFT, 0, false),
                new SeedSpec("Angular Material 3 主題配色與深淺色設計系統",
                        "利用 Material 3 的系統層級 CSS 變數（--mat-sys-*）快速微調品牌主色、圓角與間距，打造一致的視覺風格。",
                        List.of("Angular", "UI/UX"), ArticleStatus.PUBLISHED, 1, false),
                new SeedSpec("BCrypt 密碼雜湊強度與統一註冊服務設計",
                        "說明為何系統初始化帳號與外部註冊 API 應共用同一套密碼加密與驗證邏輯，避免不同路徑產生安全落差。",
                        List.of("Security", "Spring Boot"), ArticleStatus.PUBLISHED, 0, false),
                new SeedSpec("前端 HttpInterceptor 處理 401 過期與自動導回登入頁",
                        "實作 Functional HTTP Interceptor 統一注入授權標頭，並在伺服器回傳 401 時避免重複彈出提示且安全清除本地狀態。",
                        List.of("Angular", "Security"), ArticleStatus.PUBLISHED, 1, false),
                new SeedSpec("Nginx 反向代理設定與 SPA History Mode 路由處理",
                        "說明容器化部署 Angular 應用時，如何以 try_files 解決重新整理 404 問題並將 /api 請求轉發至後端服務。",
                        List.of("Docker", "DevOps"), ArticleStatus.PUBLISHED, 0, false),
                new SeedSpec("草稿：微服務拆分前的模組化單體架構評估",
                        "在團隊規模尚未擴大前，透過清晰的套件邊界與分層設計維持開發速度，並保留未來拆分獨立服務的彈性。",
                        List.of("Architecture", "Spring Boot"), ArticleStatus.DRAFT, 1, false),
                new SeedSpec("TypeScript 嚴格模式下的型別安全實踐",
                        "整理 strictNullChecks、Discriminated Unions 與 Readonly 型別在前後端資料模型對應上的實用模式。",
                        List.of("TypeScript", "Angular"), ArticleStatus.PUBLISHED, 0, false),
                new SeedSpec("草稿：CI/CD 自動化建置與容器映像掃描流程",
                        "規劃 GitHub Actions 工作流程：自動執行 Maven 建置、Angular 打包與容器弱點掃描，確保每次合併皆符合品質標準。",
                        List.of("DevOps", "Docker"), ArticleStatus.DRAFT, 1, false),
                new SeedSpec("JPA ElementCollection 與關聯表設計取捨",
                        "比較文章標籤使用 @ElementCollection 與獨立 ManyToMany 實體的優缺點，說明何時應選擇輕量集合映射。",
                        List.of("Spring Boot", "PostgreSQL"), ArticleStatus.TAKEDOWN, 0, false),
                new SeedSpec("使用純 SVG 取代 Emoji 提升跨平台介面一致性",
                        "分析不同作業系統 Emoji 渲染差異造成的版面偏移，並分享內嵌輕量 SVG 圖示系統的元件化做法。",
                        List.of("UI/UX", "Angular"), ArticleStatus.PUBLISHED, 1, false),
                new SeedSpec("草稿：PostgreSQL 備份策略與時間點還原演練",
                        "整理 pg_dump 邏輯備份與 WAL 歸檔的設定步驟，建立可定期驗證還原能力的資料庫維運標準。",
                        List.of("PostgreSQL", "DevOps"), ArticleStatus.DRAFT, 0, false),
                new SeedSpec("內容審核範例：已下架測試文章（含下架時間）",
                        "此文章示範管理員執行下架後之狀態：下架時間會寫入資料庫，其他一般使用者無法檢視，文章建立者僅可檢視與刪除。",
                        List.of("Security", "Architecture"), ArticleStatus.TAKEDOWN, 1, false),
                new SeedSpec("草稿：Angular 表單變更未儲存提醒與預填載入體驗",
                        "探討編輯頁面在非同步載入既有文章時的骨架／進度提示設計，以及如何安全地將後端資料映射至 Reactive Form。",
                        List.of("Angular", "UI/UX"), ArticleStatus.DRAFT, 1, false),
                new SeedSpec("全端專案文件撰寫指南：讓評測者五分鐘內順利啟動",
                        "一份優秀的 README 應涵蓋技術版本、一鍵啟動指令、Swagger API 文件連結、測試帳號與架構重點，降低協作溝通成本。",
                        List.of("DevOps", "Architecture"), ArticleStatus.PUBLISHED, 0, false)
        );

        LocalDateTime baseTime = LocalDateTime.now().minusDays(25);
        for (int i = 0; i < specs.size(); i++) {
            SeedSpec spec = specs.get(i);
            LocalDateTime created = baseTime.plusDays(i).plusHours((i * 3L) % 12);
            LocalDateTime lastEdited = spec.edited() ? created.plusHours(5) : null;
            LocalDateTime takedown = spec.status() == ArticleStatus.TAKEDOWN ? created.plusDays(1) : null;

            Article article = Article.builder()
                    .title(spec.title())
                    .content(spec.content())
                    .tags(new LinkedHashSet<>(spec.tags()))
                    .status(spec.status())
                    .author(authors.get(spec.authorIdx()))
                    .createdAt(created)
                    .updatedAt(lastEdited != null ? lastEdited : (takedown != null ? takedown : created))
                    .lastEditedAt(lastEdited)
                    .takedownAt(takedown)
                    .build();
            articleRepository.save(article);
        }
    }
}
