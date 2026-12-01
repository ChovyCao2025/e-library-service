# E-Library 電子圖書館服務

[![CI](https://github.com/ChovyCao2025/e-library-service/actions/workflows/ci.yml/badge.svg)](https://github.com/ChovyCao2025/e-library-service/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-ED8B00)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.9-6DB33F)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1)
![Elasticsearch](https://img.shields.io/badge/Elasticsearch-9.2-005571)
![License](https://img.shields.io/badge/license-MIT-blue)

E-Library 是一個以 Java 21 與 Spring Boot 4 建立的電子圖書館後端範例。專案採用模組化單體與分層架構，實作書目瀏覽、借閱、歸還、持久化冪等、數位授權容量與會員借閱規則，以及交易式 Outbox。

MySQL 保存全部權威業務狀態；會員、授權容量、借閱、冪等結果與 Outbox 均在本地交易中維護。

> **範圍假設**
>
> 本專案將「瀏覽書籍」定義為瀏覽書目與中繼資料。電子書採有限並發授權，數位期刊採無限並發授權。PDF/EPUB 儲存、串流閱讀、下載與 DRM 不包含在本次實作範圍。

## 功能範圍

| 功能 | 狀態 | 說明 |
| --- | --- | --- |
| 瀏覽書籍 | 已完成 | 可選 Elasticsearch 書名前綴搜尋、分類、語言、格式篩選及 bookId 尋址分頁 |
| 查詢書籍詳細資料 | 已完成 | 書目資料、出版資訊與目前可借數量 |
| 借閱書籍 | 已完成 | 會員與授權終裁、持久化冪等、同書重複借閱保護 |
| 歸還書籍 | 已完成 | 手動歸還與到期關閉，終態重放保持穩定 |
| 查看目前借閱 | 已完成 | 依狀態查詢使用者借閱，支援 loanId 尋址分頁 |
| 管理書目與授權 | 已完成 | 新增、樂觀鎖更新、上架、下架與調整電子書授權席位 |
| 數位內容閱讀 | 範圍外 | 後續可加入短效內容授權 URL 與獨立內容服務 |

## 業務假設

1. `EBOOK` 依圖書館購買的授權席位限制同時有效的 Loan 數量。
2. `JOURNAL` 採訂閱制無限並發授權，但仍計入會員個人的借閱上限。
3. 借期為 14 天；`dueAt` 到達後立即失效，數位內容沒有逾期罰款。
4. 每位有效會員同時最多借閱 5 項，同一會員不能重複借閱同一書目。
5. 會員由種子資料預置；服務會驗證會員存在且狀態為 `ACTIVE`。
6. 身分由受信任閘道注入，本機開發模式才直接使用模擬身分標頭。
7. 目前範圍不包含預約、續借、閱讀器、DRM、通知與推薦。

## 架構概覽

```mermaid
flowchart LR
    Client[API Client] --> Web[HTTP Interface]
    Web --> Catalog[Catalog Application]
    Web --> Lending[Lending Application]
    Catalog --> DB[(MySQL)]
    Catalog --> ES[(Elasticsearch 搜尋投影)]
    Lending --> DB
    DB --> Direct[afterCommit 快速投遞]
    Direct --> MQ[RocketMQ / Logging Publisher]
    XXL[XXL-JOB 調度中心] --> Compensation[Outbox 補償任務]
    DB --> Compensation
    Compensation --> MQ
    MQ --> Indexer[Catalog 搜尋消費者]
    Indexer --> ES
```

- `catalog`：書目、中繼資料、上架狀態與管理操作。
- `lending`：會員規則、數位授權容量、Loan 狀態機與借還交易。
- `shared`：錯誤模型、身分上下文、ID、設定與 Outbox。
- `api` 保存跨上下文公開契約，`application` 編排用例與交易，`domain` 保存聚合與業務規則，`infrastructure` 實作持久化端口及外部系統，`interfaces` 提供 HTTP API。
- Catalog 與 Lending 只透過彼此的 `api` 契約互動；應用層使用 Repository 端口，不直接依賴 MyBatis Mapper 或持久化 Row。

## 快速開始

### 環境需求

- JDK 21
- Docker 與 Docker Compose

### 啟動依賴

```bash
docker compose up -d mysql
```

啟用 Elasticsearch 搜尋及首次回填：

```powershell
docker compose --profile search up -d mysql elasticsearch
$env:SEARCH_ENABLED = "true"
$env:SEARCH_REBUILD_ON_STARTUP = "true"
.\mvnw.cmd spring-boot:run
```

回填完成後將 `SEARCH_REBUILD_ON_STARTUP` 設回 `false`。持續同步管理端書目異動時，同時啟動
RocketMQ，並設定 `ROCKETMQ_ENABLED=true` 與 `SEARCH_CONSUMER_ENABLED=true`：

```powershell
docker compose --profile search --profile mq up -d
```

### 啟動應用程式

Linux 或 macOS：

```bash
./mvnw spring-boot:run
```

Windows PowerShell：

```powershell
.\mvnw.cmd spring-boot:run
```

啟動後可使用：

- 書目 API：<http://localhost:8080/api/v1/books>
- Swagger UI：<http://localhost:8080/swagger-ui.html>
- 健康檢查：<http://localhost:8080/actuator/health>
- Prometheus 指標：<http://localhost:8080/actuator/prometheus>

Flyway 會自動建立資料表，加入電子書、無限授權期刊、一本單席位熱點電子書 `2000001`，以及開發與負載測試會員。

## API 快速示例

瀏覽與查看書籍：

```bash
curl "http://localhost:8080/api/v1/books?size=2&language=en&format=EBOOK"
curl "http://localhost:8080/api/v1/books/2000001"
```

借閱書籍：

```bash
curl -i -X POST "http://localhost:8080/api/v1/loans" \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-borrow-001" \
  -d '{"bookId":"2000001"}'
```

查詢與歸還：

```bash
curl "http://localhost:8080/api/v1/users/me/loans?status=BORROWED"
curl -X POST "http://localhost:8080/api/v1/loans/LOAN_ID/return"
```

業務 API 統一回傳 `200 OK`；首次借閱與冪等重放都回傳 `code: 0000`，重放另附帶 `Idempotent-Replay: true`。

開發模式預設使用者為 `10001`。可用下列受信任標頭模擬其他身分：

```text
X-User-Id: 10002
X-Role: ADMIN
```

正式環境由閘道完成驗證並重新注入身分標頭；服務不得直接信任外部使用者提供的同名標頭。

## API 與資料模型

目前 HTTP 端點如下；所有業務端點使用 `Resp<T>`，成功碼為 `0000`。

| 方法 | 路徑 | 用途 |
| --- | --- | --- |
| `GET` | `/api/v1/books` | 依書名、分類、語言與格式瀏覽已上架書目 |
| `GET` | `/api/v1/books/{bookId}` | 查詢書目及即時授權容量 |
| `POST` | `/api/v1/loans` | 以 `Idempotency-Key` 建立或重放借閱 |
| `GET` | `/api/v1/loans/{loanId}` | 查詢目前使用者的一筆借閱 |
| `POST` | `/api/v1/loans/{loanId}/return` | 歸還目前使用者的借閱 |
| `GET` | `/api/v1/users/me/loans` | 依 `BORROWED`、`RETURNED`、`EXPIRED` 或 `ALL` 查詢借閱 |
| `POST` | `/api/v1/admin/books` | 建立 `DRAFT` 書目與初始授權 |
| `PUT` | `/api/v1/admin/books/{bookId}` | 依版本號更新書目 |
| `POST` | `/api/v1/admin/books/{bookId}/publish` | 上架書目 |
| `POST` | `/api/v1/admin/books/{bookId}/offline` | 下架書目 |
| `PUT` | `/api/v1/admin/books/{bookId}/capacity` | 調整電子書授權席位 |

書目回應中的 `availability` 直接由 MySQL 的授權條款與有效 Loan 組裝：

```json
{
  "capacityType": "LIMITED",
  "licensedSeats": 5,
  "available": 4,
  "hasCapacity": true,
  "asOf": "2026-11-22T08:00:00Z",
  "source": "DATABASE"
}
```

MySQL 目前只有一份 Flyway 基線 `V1__initial_schema.sql`，其中包含最終表結構與本機演示資料：

| 表 | 當前職責 |
| --- | --- |
| `category`、`book` | 分類、書目資料、格式、上架狀態與樂觀鎖版本 |
| `members` | 會員身分及 `ACTIVE` / `SUSPENDED` 狀態 |
| `lending_capacity` | `LIMITED` 席位數或 `UNLIMITED` 授權條款 |
| `borrow_request` | `(user_id, idem_key)` 唯一的持久化借閱請求 |
| `loan` | 借閱事實、期限、關閉原因與狀態 |
| `outbox_event` | 與業務交易共同提交的待發布領域事件 |

Loan 由 `BORROWED` 經手動歸還進入 `RETURNED`，或在 `due_at` 到達時進入 `EXPIRED`。所有額度與可借判斷統一採用 `status = 'BORROWED' AND due_at > now`；查詢會即時呈現到期狀態，懶結算與 Worker 負責將該狀態持久化。借閱交易按冪等請求、會員、書目、授權容量的順序處理競爭，其中會員、書目與授權容量使用資料庫行鎖。

穩定錯誤碼集中在 `ErrorCode`：

| 範圍 | 錯誤碼 |
| --- | --- |
| 輸入與身分 | `VALIDATION_FAILED`、`MISSING_IDEMPOTENCY_KEY`、`UNAUTHENTICATED`、`FORBIDDEN` |
| 資源 | `BOOK_NOT_FOUND`、`MEMBER_NOT_FOUND`、`LOAN_NOT_FOUND` |
| 借閱規則 | `NO_LICENSE_AVAILABLE`、`BOOK_NOT_BORROWABLE`、`MEMBER_SUSPENDED`、`ALREADY_BORROWED`、`LOAN_LIMIT_EXCEEDED`、`LOAN_NOT_ACTIVE` |
| 管理與並發 | `DUPLICATE_ISBN`、`CAPACITY_BELOW_ACTIVE_LOANS`、`CAPACITY_NOT_LIMITED`、`FORMAT_CHANGE_NOT_ALLOWED`、`VERSION_CONFLICT`、`IDEMPOTENCY_KEY_REUSED` |
| 服務狀態 | `RATE_LIMITED`、`SEARCH_UNAVAILABLE`、`INTERNAL_ERROR` |

## 專案結構

```text
.
├── .github/workflows/ci.yml      # GitHub Actions 建置與測試
├── load-tests/k6-smoke.js        # k6 冒煙與熱點競爭情境
├── src/main/java/com/elibrary/
│   ├── catalog/                  # 書目邊界上下文
│   ├── lending/                  # 借閱邊界上下文
│   └── shared/                   # 共用技術能力
│       ├── kernel/               # 設定、時間與識別碼
│       ├── outbox/               # 交易式事件的領域、應用及基礎設施
│       └── web/                  # API、錯誤處理及可信身分
├── src/main/resources/
│   ├── db/migration/             # 綠地專案的單一 Flyway 基線
│   └── mybatis/                  # MyBatis XML SQL
├── src/test/                     # 單元、架構與 Testcontainers 測試
├── compose.yaml                  # 本地基礎設施
├── Dockerfile                    # 多階段應用映像
├── pom.xml
└── versions.lock                 # 已核對的工具與映像版本
```

## 核心工程決策

1. **模組化單體**：題目規模適合單一部署單元；依業務上下文分包，保留未來拆分邊界。
2. **MySQL 單一權威**：會員、授權條款、Loan、冪等請求與 Outbox 都以 MySQL 為準。
3. **持久化冪等**：`(userId, Idempotency-Key)` 對應穩定 requestId 與 loanId，回應遺失後仍可安全重放。
4. **事實計數**：有效 Loan 統一定義為 `BORROWED AND due_at > now`，授權與會員額度由有效 Loan 派生，不維護可漂移的剩餘計數。
5. **固定鎖順序**：借閱依序取得冪等請求、會員、書目與授權容量，將同一會員或同一書目的競爭序列化。
6. **到期雙層處理**：所有判斷直接比較 `dueAt`；懶結算與 Worker 只整理 `EXPIRED` 持久化狀態。
7. **交易式 Outbox**：業務資料與事件共同提交；提交後立即非同步投遞，XXL-JOB 掃描遺漏與重試事件。
8. **MyBatis XML**：Mapper 介面只保存方法契約；SQL 採顯式欄位清單，並由架構測試禁止行內 SQL 註解。
9. **簡單尋址分頁**：書目與借閱列表使用上一頁最後一筆 ID，保留穩定分頁並避免深 offset。
10. **統一 API 回應**：業務端點回傳 `Resp<T>`，呼叫端依穩定 `code` 判斷結果。
11. **可重建搜尋投影**：Elasticsearch 只保存書目；即時授權可用性由 MySQL 有效 Loan 批量派生。

## 設定

常用環境變數記錄於 [.env.example](.env.example)。主要設定如下：

| 變數 | 預設值 | 用途 |
| --- | --- | --- |
| `DB_URL` | 本機 `elibrary` MySQL | JDBC 連線字串 |
| `DB_USERNAME` / `DB_PASSWORD` | `elibrary` | 資料庫帳號與密碼 |
| `APP_ROLE` | `all` | `api`、`worker` 或 `all` |
| `DEV_AUTH_ENABLED` | `true` | 啟用本機開發身分 |
| `ROCKETMQ_ENABLED` | `false` | 啟用 RocketMQ 發布器 |
| `SEARCH_ENABLED` | `false` | 將帶 `q` 的書目搜尋切換至 Elasticsearch |
| `SEARCH_REBUILD_ON_STARTUP` | `false` | 啟動時以 MySQL 全量回填版本化索引 |
| `SEARCH_CONSUMER_ENABLED` | `false` | 消費 Catalog MQ 事件並持續更新搜尋投影 |
| `SEARCH_BATCH_SIZE` | `5000` | 首次全量回填每批處理的書目數量 |
| `ELASTICSEARCH_URIS` | `http://localhost:9200` | Elasticsearch 節點位址 |
| `XXL_JOB_ENABLED` | `false` | 啟用 Outbox 補償執行器 |
| `XXL_JOB_ADMIN_ADDRESSES` | 本機 `8088` | XXL-JOB 調度中心位址 |

### Outbox 補償任務

正常路徑在業務交易提交後，透過有界執行緒池認領該筆事件並立即發布。執行緒池飽和、RocketMQ 發送失敗或程序中途終止時，事件仍保存在 MySQL；租約到期後可由補償任務重新認領。

生產或整合環境需部署 XXL-JOB 調度中心，設定 `XXL_JOB_ENABLED=true` 與調度中心位址，並建立以下任務：

| 設定 | 值 |
| --- | --- |
| 執行器 AppName | `e-library-outbox`，或 `XXL_JOB_EXECUTOR_APP_NAME` 的實際值 |
| JobHandler | `outboxCompensationJob` |
| 建議排程 | 每 5 秒一次，依積壓量與資料庫容量調整 |

執行器預設監聽 `9999`；容器或反向代理環境需讓調度中心可以存取該連接埠，並透過 `XXL_JOB_EXECUTOR_ADDRESS` 提供調度中心實際可達的位址。`APP_ROLE` 使用 `all` 或 `worker` 時才會執行補償。

直發與補償均先寫入唯一 owner 租約，並以 owner 條件確認 `SENT`，因此同一時刻只有一條路徑持有事件。發送成功後、狀態回寫前發生故障時仍可能重複投遞，下游消費者需以 `eventId` 去重。

## 建置與測試

```bash
./mvnw clean verify
```

測試分為：

- 單元測試：借閱規則、Loan 到期邊界、授權容量、書目值物件、冪等鍵與 ID 產生器。
- 架構測試：領域層依賴規則，以及禁止 MyBatis 行內 SQL 註解。
- MySQL 整合測試：使用 Testcontainers 驗證有限授權競爭、期刊無限授權、會員上限、到期重借、冪等與停用會員。
- 搜尋整合測試：使用真實 MySQL 與 Elasticsearch 驗證回填、前綴查詢、授權可用性組裝及外部版本冪等。
- 負載冒煙：`k6 run load-tests/k6-smoke.js`。

MySQL 與 Elasticsearch 整合測試需要可用的 Docker 環境，缺少 Docker 時會依 Testcontainers 設定跳過。

## 已知限制

- 數位正文、閱讀器、內容授權與 DRM 尚未實作。
- 授權目前以單一 `LIMITED` 或 `UNLIMITED` 條款表示，尚未建模供應商合約、授權批次與計次計費。
- Elasticsearch 目前維持書名開頭比對語義；相關性、多語言分析器與模糊搜尋屬於後續搜尋能力。
- RocketMQ、XXL-JOB 聯合故障與積壓恢復仍需在完整基礎設施環境驗收。

本專案採用 [MIT License](LICENSE)。
