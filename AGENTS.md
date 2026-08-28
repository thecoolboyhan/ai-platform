# AI 中台项目

## ⭐ 项目首要目标（最重要，优先于一切其他考量）

> **本项目的首要目的是让项目所有者通过实践学习并熟悉 Java / Spring 生态系统的最新特性。**

这是一个**学习型项目**。业务功能（AI 分析大屏数据）是载体，**掌握新特性才是目的**。

**因此，所有 AI 助手（hermes / CodeBuddy / Cursor / Codex 等）在修改本项目时，请遵循：**

1. **优先使用现代特性写法**，即使老写法也能工作。能用 `record` 就别写一堆 getter/setter，
   能用 `switch` 模式匹配就别写 `if/else` 类型判断，能用 `RestClient` 就别用 `RestTemplate`。
2. **使用新特性时，请在代码注释或 `CHANGELOG.md` 中说明"为什么这里用这个特性、它解决了什么问题"**。
   解释性文字是这个项目的重要产出，甚至是比功能本身更重要的产出。
3. **不要为了"稳定/保守"而回避新特性**。这里不是生产环境，出错的代价远低于学习的收益。
4. **发现更现代的写法时，主动提出并改造**，即使原有代码能正常工作。
5. 若某个特性在当前场景下**确实不适用**，请说明原因，而不是默默跳过。

### 新特性采用优先级指引

优先采用以下特性（由高到低，均为本项目可直接落地）：

| 优先级 | 特性 | 本项目适用场景 |
|--------|------|----------------|
| ★★★ | `record` / `record pattern` | DTO 层（`DashboardDTO` 等大量样板代码） |
| ★★★ | `RestClient`（替代 `RestTemplate`） | `BillingApiClient` 的 HTTP 调用 |
| ★★★ | `@ConfigurationProperties` + record 绑定 | 替代散落的 `@Value` 配置 |
| ★★☆ | **虚拟线程**（`spring.threads.virtual.enabled=true`） | 阻塞 IO 场景（等 billing HTTP + Ollama 推理） |
| ★★☆ | **结构化并发** `StructuredTaskScope` | 并发调用多个数据源后聚合 |
| ★★☆ | `switch` 表达式 / 模式匹配 | 替换类型判断、`if/else` 分支 |
| ★☆☆ | `sealed` interface / class | 建模分析类型（daily / monthly） |
| ★☆☆ | `ScopedValue` | 替代 ThreadLocal 传递请求上下文 |
| ★☆☆ | `var`、`String.formatted()`、`List.of` 等 | 日常简化 |

尚未采用的特性记录在「待办事项 · 新特性改造」中。

## 项目概述

AI 中台 - 基于 Spring AI 2.0.1 + Ollama + JDK 25 的数据分析平台。
当前阶段：对接 billing 计费系统的经营数据大屏，提供 AI 智能分析能力。

**现代化状态（2026-08-28 已完成全面改造）**：全项目已采用 Java 21+ 现代写法——
DTO 全部 `record` 化、HTTP 调用使用**声明式 HTTP Interface**（Spring 6）、
配置使用 `@ConfigurationProperties` + record 绑定、启用**虚拟线程**、
多数据源并发使用**结构化并发** `StructuredTaskScope`、分析周期用 `sealed` interface 建模。
详见 CHANGELOG 与「新特性改造」章节。

**⚠️ 使用 preview 特性**：本项目使用 `StructuredTaskScope`（Java 25 仍为 preview），
**运行期必须带 `--enable-preview`**，详见「已知坑」第 8 条。

## AI 协作规范（AI 必读）

本文件是给所有 AI 助手（CodeBuddy / hermes / Cursor / Codex 等）阅读的项目说明书。

**修改代码前**
1. **先读本文件顶部的「⭐ 项目首要目标」**——本项目是学习型项目，新特性优先于保守写法
2. 先读本文件的「已知坑」章节，避免重复踩坑
3. 修改前确认不会破坏已有的架构约定（见「AI 分析优化架构」）

**修改代码后（强制）**
1. 更新 `CHANGELOG.md`：在**文件顶部**追加记录，**重点写"为什么改"**（决策原因），
   不要复述"改了什么"（那些看 git diff 就知道）
2. **若本次引入了新特性，必须在 `CHANGELOG.md` 中说明该特性的作用与学习要点**
   （这是本项目的核心产出之一，不是可选项）
3. 若发现新的坑（API 反直觉行为、易错点），同步更新本文件的「已知坑」
4. 若改动影响架构/目录/接口，同步更新本文件对应章节
5. 若采用了「新特性采用优先级指引」中的某项，更新「待办事项 · 新特性改造」的勾选状态

**约束**
- `AGENTS.md` 保持精简（≤ 400 行），只放**稳定**信息；流水账一律写进 `CHANGELOG.md`。
  若接近上限，优先压缩 ASCII 图、冗长配置示例等低信息密度内容
- 不要删除历史记录，`CHANGELOG.md` 只追加不覆盖
- **不要以"保持简单/避免风险"为由拒绝使用新特性**；若特性确不适用，写明理由

## 已知坑（踩过的坑，勿重复踩）

### Spring AI

1. **`augmentSystemMessage(String)` 是替换，不是追加**
   内部实现 `systemMessage.mutate().text(newText)`，`Builder.text()` 为直接赋值。
   用它会**覆盖整个 defaultSystem**（分析规则、输出格式全丢），导致报告解析为空且**静默失效**。
   正确做法：用 `augmentSystemMessage(Function)` 重载手动拼接 `systemMessage.getText()`。

2. ~~**`maxTokens` 不会自动生效**~~ **（已修复）**：须经 `defaultOptions` 显式传递。

### Spring Boot 4.x / Jackson 3

3. **Jackson 3 包路径是 `tools.jackson`，不是 `com.fasterxml`**
   Spring Boot 4 已迁移到 Jackson 3，导入时注意包名。

4. ~~**`RestTemplateBuilder` 自动配置已移除**~~ **（已解决）**
   Spring Boot 4.x 移除该自动配置，`RestTemplate` 亦进入维护模式。
   原 `RestTemplateConfig`（手动 new 绕过）**已删除**，现由
   `RestClientConfig` + `BillingHttpInterface`（声明式）取代。

### 本项目实现细节

5. **`static/index.html` 无 Controller 引用是正常现象**
   由 Spring Boot 默认静态资源映射提供（访问 `http://localhost:8081/`），**不是死代码**。

6. **SSE 流式接口必须把全流程包进 `Flux.defer`**
   数据获取若在流外同步调用，异常会退化为 HTTP 500，`onErrorResume` 覆盖不到。

7. ~~**topClients / providerCosts URL 硬编码**~~ **（已修复）**
   改为声明式 HTTP Interface，路径写在 `@GetExchange` 注解上。

### Java 25 preview 特性

8. **用 preview 特性必须同时配置「编译期 + 运行期」参数**
   本项目使用 `StructuredTaskScope`（JEP 505，Java 25 仍为 preview）。
   只配 `maven-compiler-plugin` 的 `<compilerArgs>--enable-preview</compilerArgs>` **不够**：
   编译出的 class 版本号为 69.65535（preview 标记），JVM 加载时会抛
   `UnsupportedClassVersionError: Preview features are not enabled`。
   必须同时给 `spring-boot-maven-plugin` 配
   `<jvmArguments>--enable-preview</jvmArguments>`；
   打包后运行同样需要 `java --enable-preview -jar xxx.jar`。

9. **pom.xml 注释中不能出现连续两个短横线 `--`**
   XML 规范限制，写了会导致 POM 解析失败：
   `in comment after two dashes (--) next character must be >`。
   所以**不要**在 pom 注释里直接写 `--enable-preview` 这样的 JVM 参数名。

### Jackson 3 注意事项

10. **Jackson 3 模块化：注解与 databind 分离**
    `tools.jackson.annotation`（如 `@JsonInclude`、`@JsonProperty`）
    不随 `spring-boot-starter-json` 自动引入，需要时得单独加依赖。
    本项目 `ApiResponse` 原本想加 `@JsonInclude(NON_NULL)`，因缺少该模块而移除。

11. **Jackson 3 对 record 支持良好（已验证）**
    支持嵌套 record、`List<record>`、泛型 record（配合 TypeFactory）、
    缺失字段置 null（不抛异常）。DTO 可放心用 record。

### Spring AI 2.0 API 细节

12. **`defaultOptions()` 接受的是 `ChatOptions.Builder` 接口**
    而 `OllamaChatOptions.builder()` 返回具体类 `OllamaChatOptions.Builder`
    （继承 `AbstractBuilder`，未直接声明实现 `ChatOptions.Builder`），
    Java 类型推断无法自动匹配，需**显式向上转型**：
    `.defaultOptions((ChatOptions.Builder) OllamaChatOptions.builder().maxTokens(n))`

## 变更记录

最近修改见 [CHANGELOG.md](./CHANGELOG.md)（按时间倒序）。

## 技术栈

| 组件 | 版本 |
|------|------|
| JDK | 25 (GraalVM CE 25.0.2) |
| Spring Boot | 4.1.1 |
| Spring AI | 2.0.1 |
| 构建工具 | Maven 3.9.16 |
| AI 模型 | Ollama (deepseek-r1:7b) |
| 序列化 | Jackson 3.1.5 (tools.jackson) |

## 项目结构

```
ai-platform/
├── pom.xml
├── AGENTS.md                                  # 项目说明书（给 AI 读，稳定信息）
├── CHANGELOG.md                               # 变更日志（AI 每次改完追加）
├── src/main/java/com/wiseco/aiplatform/
│   ├── AiPlatformApplication.java              # 启动类
│   ├── config/
│   │   ├── SpringAiConfig.java                 # ChatClient 配置：System Prompt + Advisor + Options
│   │   ├── RestClientConfig.java               # 【新】RestClient + 声明式 HTTP Interface 装配
│   │   ├── BillingHttpInterface.java           # 【新】声明式 HTTP 接口（@GetExchange）
│   │   ├── BillingProperties.java              # 【新】billing.api.* 配置（record 绑定）
│   │   └── AnalysisProperties.java             # 【新】analysis.* 配置（record 绑定）
│   ├── advisor/
│   │   └── AnalysisRuleAdvisor.java            # 分析规则 Advisor（动态注入时间上下文）
│   ├── dto/                                    # 【全 record 化】
│   │   ├── DashboardDTO.java                   # 大屏数据 record（嵌套 record，镜像 billing）
│   │   ├── AnalysisRequest.java                # 分析请求 record + sealed AnalysisPeriod
│   │   ├── AnalysisReport.java                 # 分析报告 record（含 DashboardDataSummary）
│   │   └── ApiResponse.java                    # 统一响应 record（泛型）
│   ├── client/
│   │   └── BillingApiClient.java               # Billing 客户端（含结构化并发 fetchSnapshot）
│   ├── repository/
│   │   └── AnalysisHistoryRepository.java      # 分析历史持久化（文件存储）
│   ├── service/
│   │   ├── DashboardAnalysisService.java       # AI 分析核心服务
│   │   ├── AnalysisPromptTemplate.java         # Prompt 模板（文本块 + formatted）
│   │   └── DataSourceService.java              # 数据源服务（未来扩展）
│   └── controller/
│       ├── AnalysisController.java             # 分析 REST API
│       └── HealthController.java               # 健康检查
└── src/main/resources/
    ├── application.yml
    ├── application-datasource.yml              # 数据库直连配置模板
    ├── schema-analysis-history.sql             # 分析历史表 DDL（备用）
    └── static/
        └── index.html                          # 前端分析看板（Vue2 + Element UI + ECharts）
```

## AI 分析优化架构（P0-P3）

调用链：`前端` → `billing API`(HTTP Interface) → `数据摘要` → `ChatClient`(P0+P2+P1) → `Ollama` → `结构化报告` → `存历史`(P3)

| 组件 | 实现位置 | 作用 | 变更频率 |
|------|---------|------|----------|
| **System Prompt** (P0) | `SpringAiConfig.defaultSystem` | 定义 AI 角色、输出格式、必守规则 | 低频 |
| **PromptTemplate** (P1) | `AnalysisPromptTemplate` | 数据摘要 → 标准文本（文本块） | 中频 |
| **Advisor** (P2) | `AnalysisRuleAdvisor` | 注入动态上下文（当前/昨日/上周日期） | 几乎不变 |
| **History** (P3) | `AnalysisHistoryRepository` | 保存/加载上期结果，支持跨期对比 | 无需变更 |

## API 接口

### 1. AI 分析大屏数据（同步）
```
POST /api/analysis/dashboard
Content-Type: application/json

{
    "type": "daily",       // daily | monthly
    "date": "20260828",    // yyyyMMdd 或 yyyyMM
    "query": "今天的数据有什么异常？"  // 可选自定义问题
}
```

**入参校验**：`AnalysisRequest` 是 record + **紧凑构造器**，在构造时即校验：
- `type` 为空则默认 `daily`；非 daily/monthly 抛 `IllegalArgumentException` → **400**
- `date` 为空抛异常 → **400**
校验发生在反序列化阶段，**非法请求不会进入业务层**（已验证返回 400 而非 500）。

### 2. AI 分析大屏数据（流式 SSE）
```
POST /api/analysis/dashboard/stream
Content-Type: application/json
Accept: text/event-stream
```

**SSE 事件协议**（单次请求内完成，只调用一次模型）：

```
data: <AI 输出分片>                     # 多次，无 event 名
...
event: report
data: {"insights":[...],"anomalies":[...],"suggestions":[...],...}

# 出错时：
event: error
data: AI 分析失败: <原因>
```

- 用**命名事件**区分内容分片与结构化报告（两者都是字符串，不加 event 名无法区分）
- 前端按 `\n\n` 分块解析，见 `index.html` 的 `parseSSE()`
- 流结束后服务端会顺带构建并保存分析历史（P3）

### 3. 获取原始大屏数据（代理 billing API）
```
GET /api/analysis/dashboard/raw?type=daily&date=20260828
```

### 4. 【新】并发获取大屏全量数据（结构化并发）
```
GET /api/analysis/dashboard/snapshot?type=daily&date=20260828&bizType=all
```

用 `StructuredTaskScope` **并发**拉取 dashboard + topClients + providerCosts 三个接口，
耗时从 `t1+t2+t3` 降为 `max(t1,t2,t3)`。返回 `DashboardSnapshot` record（含三份数据）。
底层由虚拟线程承载，子任务生命周期被严格限制在 try-with-resources 作用域内。

### 5. 健康检查
```
GET /api/ping
GET /api/ai/health      # 测试 Ollama 连接
```

## 配置说明

### application.yml 关键配置

配置项由两个 **record** 通过 `@ConfigurationProperties` 构造器绑定
（在 `SpringAiConfig` 上以 `@EnableConfigurationProperties` 注册）：

| 配置前缀 | record | 主要字段 |
|---------|--------|---------|
| `billing.api` | `BillingProperties` | `baseUrl`、`endpoints.{dashboard,topClients,providerCosts}`、超时 |
| `analysis` | `AnalysisProperties` | `maxTokens`、`defaultQuery`、`history.{dir,enabled}` |
| `spring.ai.ollama` | Spring AI 自动配置 | `base-url`、`chat.model`、`chat.options` |
| `spring.threads.virtual` | Spring Boot 自动配置 | `enabled: true`（虚拟线程） |

- `AnalysisProperties` 在**紧凑构造器**中提供默认值兜底，缺省也能启动
- 完整配置见 `application.yml`；数据库直连模板见 `application-datasource.yml`
  （启用：在 `application.yml` 加 `spring.profiles.include: datasource`）

## 启动方式

```bash
# 1. 确保 Ollama 已启动且 deepseek-r1:7b 模型已下载
# 2. 确保 billing 项目已启动（localhost:8080）
# 3. 启动 AI 中台
cd ~/IdeaProjects/ai-platform
./mvnw spring-boot:run

# 或编译打包后运行
./mvnw clean package -DskipTests
java --enable-preview -jar target/ai-platform-0.0.1-SNAPSHOT.jar
```

**⚠️ 关于 `--enable-preview`（必读）**

本项目使用 `StructuredTaskScope`（Java 25 中仍为 **preview** 特性，JEP 505），
因此编译期与运行期**都必须**带 `--enable-preview`：

- `./mvnw spring-boot:run`：**无需手动加**
  —— pom.xml 中 `spring-boot-maven-plugin` 已配 `<jvmArguments>--enable-preview</jvmArguments>`
- `java -jar` 运行：**必须手动加** `java --enable-preview -jar xxx.jar`，
  否则抛 `UnsupportedClassVersionError: Preview features are not enabled`
- IDE 运行：需在 Run Configuration 的 VM options 中加上该参数

若不想依赖 preview 特性，可移除 `BillingApiClient.fetchSnapshot` 中的
`StructuredTaskScope` 用法（虚拟线程不属 preview，可放心保留）。

## 待办事项 · 新特性改造（学习导向，配合项目首要目标）

> 完成任一项后，请在 `CHANGELOG.md` 说明该特性的作用与学习要点，并勾选下方复选框。

**✅ 已完成（2026-08-28）**
- [x] **DTO 改用 `record`**：4 个 DTO 全部 record 化，样板代码减少约 45%
- [x] **`RestTemplate` → `RestClient`**：并进一步升级为**声明式 HTTP Interface**（Spring 6），
      已消除 topClients/providerCosts 的硬编码 URL
- [x] **`@ConfigurationProperties` + record 绑定**：`BillingProperties` / `AnalysisProperties`
- [x] **启用虚拟线程**：`application.yml` 已开启（零代码改动）
- [x] **结构化并发 `StructuredTaskScope`**：`BillingApiClient.fetchSnapshot` + 新接口 `/dashboard/snapshot`
- [x] `switch` 表达式 / 模式匹配：`AnalysisRequest.periodOf`
- [x] `sealed` interface：`AnalysisRequest.AnalysisPeriod`（Daily / Monthly），日期计算已委托给它
- [x] `var`、`String.formatted()`、`String.strip()`、`List.of`、`Optional`、文本块：已全面采用

### 学习要点索引

完整索引（16 项：特性 → 看哪个文件 → 核心学习点）见
[CHANGELOG.md · 全面现代化改造](./CHANGELOG.md) 的「学习要点索引」小节。
简表如下，每个改造点的**代码注释里都写了原理说明**：

| 特性 | 入口文件 |
|------|---------|
| `record` 基础 / 泛型 | `dto/ApiResponse.java` |
| `record` 嵌套 + Jackson | `dto/DashboardDTO.java` |
| **紧凑构造器**校验 | `dto/AnalysisRequest.java` |
| `sealed` + 穷尽性 | `dto/AnalysisRequest.java` |
| `switch` 模式匹配 | `AnalysisRequest.periodOf()` |
| **声明式 HTTP Interface** | `config/BillingHttpInterface.java` |
| `RestClient` | `config/RestClientConfig.java` |
| `@ConfigurationProperties` + record | `config/BillingProperties.java` |
| 配置默认值兜底 | `config/AnalysisProperties.java` |
| **结构化并发** | `client/BillingApiClient.fetchSnapshot()` |
| 虚拟线程 | `application.yml`（一行配置） |
| 文本块 + `formatted` | `service/AnalysisPromptTemplate.java` |
| `Optional` 链式 | `DashboardAnalysisService.buildSummary()` |
| `var` / `strip()` | 各 Service / Advisor |
| record 作多返回值 | `BillingApiClient.DashboardSnapshot` |
| Advisor 陷阱 | `advisor/AnalysisRuleAdvisor.java` |

**验证 preview 特性是否生效**：
```bash
jcmd <pid> Thread.print | grep -c "VirtualThread"   # 确认虚拟线程（应 > 0）
curl -s "localhost:8081/api/analysis/dashboard/snapshot?type=daily&date=20260828"  # 结构化并发
```

**待探索（尚未使用）**
- [ ] `ScopedValue`：替代 ThreadLocal 传递请求上下文（本项目暂无 ThreadLocal 场景）
- [ ] `record pattern`（解构模式）：需配合 instanceof 场景，暂无自然用例
- [ ] HTTP Interface 的响应式变体（`@HttpExchange` 返回 `Mono`/`Flux`）
- [ ] `JEP 468` 派生创建（withers，仍在预览阶段）
- [ ] GraalVM 原生镜像编译（项目用的是 GraalVM CE，天然具备条件）

## 待办事项（功能与稳定性，按优先级）

高优先级：
- [ ] 全局异常处理器（`@RestControllerAdvice`）：目前异常直接抛，无统一错误码/响应结构
      （注：record 紧凑构造器校验已能拦住非法入参返回 400，但业务异常仍未统一处理）
- [ ] `extractSection` 依赖 AI 严格按标记输出，模型偏离格式时报告为空列表，需兜底
- [ ] CORS 配置：目前全项目无 `WebMvcConfigurer`/`@CrossOrigin`，仅因同源可用，
      前端独立部署即失败

中优先级：
- [ ] `buildSummary` 中 `dashboardData.kpi()` 未判空，billing 返回异常结构时 NPE
      （同一方法内 trend/topClients/providerCosts 已用 Optional 保护，kpi 尚未处理）
- [ ] `Advisor` 用 `LocalDate.now()` 而非分析的 `date` 参数，分析历史日期时上下文会误导 AI
- [ ] 单元测试：目前仅有一个空 `contextLoads`，核心解析/摘要逻辑零覆盖

低优先级：
- [ ] 分析结果缓存（同一 type+date 重复分析直接返回）
- [ ] `DataSourceService` 与 `DashboardAnalysisService` 职责重叠，可考虑合并或明确边界

**✅ 已解决（2026-08-28 改造中顺带完成）**
- [x] 请求参数校验：record 紧凑构造器 + `AnalysisPeriod` sealed 建模，非法入参返回 400
- [x] `max-tokens` 未生效：已通过 `defaultOptions` 正确传递
- [x] `topClients`/`providerCosts` 硬编码 URL：改为声明式 HTTP Interface
- [x] 历史目录硬编码：已配置化（`analysis.history.dir`），由 `AnalysisProperties` 绑定

## 未来扩展

- 多数据源直连（read-only 账号 + SQL 白名单）、更多项目接入
- 历史存储切换为数据库（替换 `AnalysisHistoryRepository` 实现）
- 定时分析报告（cronjob 触发）
- 监控其他项目健康状态 + 自动恢复（设计探讨中）