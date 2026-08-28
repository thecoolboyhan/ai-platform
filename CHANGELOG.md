# 变更日志

> 本文件记录每次 AI 会话对项目所做的修改，**按时间倒序**排列。
>
> 给 AI 的规则：完成修改后请在本文件**顶部**追加一条记录，重点写**为什么改**（决策原因），
> 而不是复述改了什么（那些看 git diff 就知道）。遇到坑点请同步更新 `AGENTS.md` 的「已知坑」章节。
>
> ⚠️ **本项目是学习型项目**：首要目的是让所有者熟悉 Java / Spring 新特性，
> 而非交付生产级功能。引入新特性时请一并说明其**作用与学习要点**。

## 2026-08-28 · 文档同步：补全新特性学习要点与过时信息修正

**背景**：上一轮完成代码改造后，文档滞后于代码——`AGENTS.md` 中仍写着
"代码写法仍有大量 Java 8 风格残留"、"待办事项"里列着已完成的项，
且项目结构未反映新增的 4 个文件、删除的 `RestTemplateConfig`。
对学习型项目而言，**文档与代码脱节会直接削弱学习价值**（AI 会按过时描述重复改造）。

**修正的过时信息**：
- 「项目概述」：从"大量 Java 8 风格残留"改为已完成改造的准确描述，并加 preview 特性运行警告
- 「已知坑」第 4 条：`RestTemplateConfig` **已删除**，改为说明现由 RestClientConfig 取代
- 「项目结构」：补充 `RestClientConfig` / `BillingHttpInterface` / `BillingProperties` /
  `AnalysisProperties`，移除已删除的 `RestTemplateConfig`，DTO 目录标注"全 record 化"
- 「API 接口」：新增第 4 项 `/dashboard/snapshot`（结构化并发），健康检查顺延为第 5 项；
  同步接口补充"紧凑构造器校验返回 400"的说明
- 「配置说明」：补全虚拟线程、超时、endpoints、`analysis.*` 等新增配置项，
  并说明两个 record 的绑定方式与默认值兜底机制
- 「启动方式」：新增「⚠️ 关于 `--enable-preview`」小节，区分
  `spring-boot:run`（已自动配）/ `java -jar`（须手动加）/ IDE（须配 VM options）三种场景
- 「待办事项」：将已完成的 4 项（参数校验、max-tokens、硬编码 URL、历史目录配置化）
  移入"已解决"，剩余项细化描述（如 kpi 未判空、DataSourceService 职责重叠）

**新增内容**：
- 「学习要点索引」表格：16 行，每行给出**特性 → 看哪个文件 → 核心学习点**，
  让所有者能按图索骥阅读代码注释（这是本项目最重要的产出之一）
- 补充两条验证命令：`jcmd Thread.print` 查虚拟线程、curl 验证结构化并发接口

**为什么这么做**：
- 学习项目的价值不只在"代码用了新特性"，更在**留下可追溯的理解路径**。
  没有索引，几周后回看会忘记"当时为什么这么写、该去哪看"
- 过时文档比没有文档更有害：AI 读到"仍有 Java 8 残留"会重复做已完成的工作

---

## 2026-08-28 · 全面现代化改造（Java 25 新特性激进采用）

**背景**：项目所有者明确要求"按最新特性、最激进地改造"。
改造前项目虽使用 JDK 25 / Spring Boot 4.1.1 / Spring AI 2.0.1，
但代码大量停留在 Java 8 风格（手写 getter/setter、RestTemplate、@Value 散落）。

**改造清单**（每项均已在代码中注释说明学习要点）：

| 改造项 | 特性 | 效果 |
|--------|------|------|
| 4 个 DTO 全部 record 化 | `record` | `DashboardDTO` 142→80 行，`AnalysisReport` 97→69 行，样板代码减少约 45% |
| 声明式 HTTP 客户端 | Spring 6 **HTTP Interface** | `BillingApiClient` 三个方法从约 15 行/个降为 2 行，消除手工拼 URL 与泛型地狱 |
| `RestTemplate` → `RestClient` | Spring 6.1 | 官方继任者；底层用 `JdkClientHttpRequestFactory`（Java 11 HttpClient，支持 HTTP/2） |
| 配置绑定 | `@ConfigurationProperties` + record | 4 处散落的 `@Value` 集中为 2 个 record，类型安全、可校验、可单测 |
| 并发拉取三接口 | **结构化并发** `StructuredTaskScope` | 新增 `/api/analysis/dashboard/snapshot`，耗时从 t1+t2+t3 降为 max(t1,t2,t3) |
| 请求线程模型 | **虚拟线程** | `spring.threads.virtual.enabled=true`，一行配置零代码改动 |
| 建模分析周期 | `sealed` interface + switch 模式匹配 | `AnalysisRequest.AnalysisPeriod`，编译期穷尽性检查 |
| 日期计算 | 委托 sealed 类型 | `AnalysisHistoryRepository` 消除 20 行 if/else 手工月份计算 |
| 文本处理 | 文本块 + `formatted()` + `strip()` | Prompt 构建从 20 次 append 改为单个文本块，所见即所得 |
| 空值处理 | `Optional` 链式 | `buildSummary` 消除三层 if-null 嵌套 |
| 入参校验 | record **紧凑构造器** | 非法 type/date 返回 400 而非 500（已验证） |

**新增文件**：`BillingProperties`、`AnalysisProperties`、`RestClientConfig`、`BillingHttpInterface`
**删除**：`RestTemplateConfig`（被 RestClientConfig 取代）

### 本次踩到的坑（已同步至 AGENTS.md）

1. **`tools.jackson.annotation` 模块未随 starter 引入**
   Jackson 3 模块化后注解与 databind 分离，`@JsonInclude` 不可用，已移除（非必需）。

2. **`defaultOptions` 签名接受 `ChatOptions.Builder` 接口**
   而 `OllamaChatOptions.builder()` 返回具体类 `OllamaChatOptions.Builder`
   （继承 `AbstractBuilder`，未直接声明实现该接口），需**显式向上转型**才能编译通过。

3. **preview 特性需要运行期参数（最易踩）**
   使用 `StructuredTaskScope` 后，编译器把 class 版本标为 69.65535。
   仅配 maven-compiler-plugin 的编译参数**不够**，`spring-boot:run` 启动会抛
   `UnsupportedClassVersionError: Preview features are not enabled`。
   解决：在 spring-boot-maven-plugin 加 `<jvmArguments>--enable-preview</jvmArguments>`。
   打包运行同理：`java --enable-preview -jar xxx.jar`。

4. **XML 注释不能含连续双横线**
   在 pom.xml 注释里写 `--enable-preview` 会导致 POM 解析失败
   （`in comment after two dashes (--) next character must be >`）。
   注意：正确 JVM 参数必须是双横线，只能调整注释写法，不能改参数。

**验证结果**（全部通过）：
- 编译通过；应用启动 0.86s
- 结构化并发 snapshot 接口：三接口并发拉取并正确聚合
- record 嵌套反序列化（含 `List<record>`）：正常
- 声明式 HTTP Interface + Jackson 3 + record 全链路打通
- SSE 流式：Ollama 不可用时正确降级 `event:error` 而非 500
- 虚拟线程：`jcmd Thread.print` 确认进程中存在 `VirtualThread`
- 紧凑构造器校验：非法 type / 空 date 均返回 400

### 学习要点索引（完整版）

> 按图索骥：想回顾某个特性，直接打开对应文件读注释，注释里都写了原理。

| 特性 | 看哪个文件 | 核心学习点 |
|------|-----------|-----------|
| `record` 基础 | `dto/ApiResponse.java` | 访问器是 `code()` 不是 `getCode()`；record 可声明泛型；可含静态工厂方法 |
| `record` 嵌套 + Jackson | `dto/DashboardDTO.java` | 嵌套 record 表达 JSON 层级；Jackson 3 已验证支持嵌套、`List<record>`、缺失字段置 null |
| **紧凑构造器** | `dto/AnalysisRequest.java` | 无参数列表、编译器自动赋值；在构造期校验，可替代部分 Bean Validation |
| `sealed` + 穷尽性 | `dto/AnalysisRequest.java` | `permits` 限定子类；record 隐式 final 天然适配；**新增子类时 switch 编译报错** |
| `switch` 模式匹配 | `AnalysisRequest.periodOf()` | 箭头语法 + 表达式返回值；配合 sealed 无需 default 分支 |
| **声明式 HTTP Interface** | `config/BillingHttpInterface.java` | `@GetExchange` 注解；框架动态代理生成实现；注释里有改造前后的代码对比 |
| `RestClient` | `config/RestClientConfig.java` | RestTemplate 的官方继任者；`JdkClientHttpRequestFactory`（Java 11 HttpClient，支持 HTTP/2） |
| `@ConfigurationProperties` + record | `config/BillingProperties.java` | 构造器绑定（Boot 3 起自动推断）；relaxed binding；嵌套 record 对应 yml 层级 |
| 配置默认值兜底 | `config/AnalysisProperties.java` | 紧凑构造器中修改参数即改变最终字段值 |
| **结构化并发** | `client/BillingApiClient.fetchSnapshot()` | `StructuredTaskScope` vs `CompletableFuture`：子任务不泄漏、失败自动取消；`fork`/`join`/`get` |
| 虚拟线程 | `application.yml` | 一行配置零代码；IO 密集场景收益最大；与结构化并发天然配合 |
| 文本块 + `formatted` | `service/AnalysisPromptTemplate.java` | 告别 20 次 `append`；文本块自动去缩进；末尾 `"""` 位置决定是否保留换行 |
| `Optional` 链式 | `DashboardAnalysisService.buildSummary()` | 消除 if-null 嵌套；`map`/`filter`/`orElse` 组合 |
| `var` / `strip()` / `formatted()` | 各 Service / Advisor | `strip()` 与 `trim()` 区别（Unicode 感知 vs 仅 ASCII） |
| record 作多返回值 | `BillingApiClient.DashboardSnapshot` | Java 无多返回值，record 一行搞定且类型安全 |
| Advisor 陷阱 | `advisor/AnalysisRuleAdvisor.java` | `augmentSystemMessage(String)` 是**替换非追加**，必须用 Function 重载 |

---

## 2026-08-28 · 明确项目首要目标为「学习新特性」

**背景**：项目所有者明确表示，创建本项目的目的是**通过使用来熟悉和学习 Java / Spring 生态的新特性**，
业务功能只是载体。此前项目技术栈虽新（JDK 25 / Spring Boot 4.1.1 / Spring AI 2.0.1），
但代码写法大量停留在 Java 8 风格，学习收益几乎为零。

**改动**：
- `AGENTS.md` 顶部新增「⭐ 项目首要目标」章节，置于**所有内容之前**（AI 对文件开头注意力最高）
  - 明确"新特性优先于保守写法"，禁止以"保持简单/避免风险"为由回避新特性
  - 新增「新特性采用优先级指引」表格（★★★ → ★☆☆），标注各项在本项目的适用场景
- 协作规范增加强制条款：引入新特性必须在 CHANGELOG 说明其作用与学习要点
- 新增「待办事项 · 新特性改造」勾选清单（三个梯队）
- 修正「已知坑」第 2 条：`maxTokens` 问题已由 hermes 修复，标记为已解决并保留原说明
- 「已知坑」第 4 条补充：RestTemplate 已进入维护模式，正确方向是迁移 `RestClient`

**为什么这么设计**：
- 目标声明必须**前置**。若埋在文件中段，AI 很可能读不到就动手改代码，写出保守的 Java 8 风格实现
- 给出**优先级表格**而非泛泛而谈，是因为"多用新特性"这类要求太空泛，AI 无从下手；
  具体到"DTO 用 record""RestTemplate 换 RestClient"，才能直接落地
- 保留已修复的坑记录（加删除线）而非删除，避免后人重复排查

**新特性学习要点**（本次涉及的项目配置层面）：
- 虚拟线程在本项目是**零代码改动**的高性价比特性：仅需 `spring.threads.virtual.enabled=true`。
  本项目属阻塞 IO 密集（HTTP 调 billing + 等待 Ollama 推理），正是虚拟线程的最优场景

---

## 2026-08-28 · 流式接口单次调用改造（模型调用减半）

**背景**：前端完成一次分析会调用模型**两次**——先 `/stream` 流式展示，再 `/dashboard` 同步取结构化报告。
同一份数据推理两遍，用户等待时间和算力开销都翻倍。

**改动**：
- `DashboardAnalysisService.analyzeStream` 返回类型 `Flux<String>` → `Flux<ServerSentEvent<String>>`
  - 流式转发的同时用 `StringBuilder` 累积全文，流结束后就地构建结构化报告
  - 末尾追加 `event: report` 事件携带报告 JSON，前端无需二次调用
  - 整体用 `Flux.defer` 包裹，使「数据获取」阶段的异常也能降级为 `event: error`
- `AnalysisController.analyzeDashboardStream` 返回类型同步调整
- `index.html` 删除第二次同步调用，新增 `parseSSE()` 按 `\n\n` 分块解析事件

**为什么这么设计**：
- 用**命名事件**区分内容分片与报告（都是字符串，不加 event 名前端无法区分）
- 已核对 Spring 7.0.9 `ServerSentEventHttpMessageWriter` 源码：非 `ServerSentEvent` 元素会被
  自动包装生成 `data:` 前缀，因此对旧解析方式保持兼容
- `Flux.defer` 包裹全流程是必需的：`billingApiClient.getDashboardData()` 若在流外同步调用，
  异常会退化为 HTTP 500 白屏，`onErrorResume` 覆盖不到

**验证**：编译通过；应用启动正常；billing 离线 / Ollama 离线均返回 `event:error` 而非 500。
完整端到端（真实模型输出）未验证——环境无可用 Ollama 实例。

---

## 2026-08-28 · 修复 Advisor 覆盖 System Prompt（P0 级静默故障）

**背景**：`AnalysisRuleAdvisor` 引入后，AI 不再按 `【关键发现】` 等格式输出，
导致 `extractSection` 解析出的 insights / anomalies / suggestions 全为空列表。

**根因**：`Prompt.augmentSystemMessage(String)` 名字叫 augment，实际是**整体替换**——
内部实现为 `systemMessage.mutate().text(newSystemText)`（`Builder.text()` 是直接赋值）。
原代码用它注入日期上下文，把 `defaultSystem` 中的分析规则与输出格式**整个覆盖**掉了。
该故障不抛异常、静默失效，极难排查。

**改动**：`AnalysisRuleAdvisor` 改用 `augmentSystemMessage(Function)` 重载手动拼接原文，
并处理无 system message 的边界（避免拼出多余空行）。

**为什么这么设计**：保留 `defaultSystem`（静态规则）+ `Advisor`（动态上下文）的分层，
两者必须叠加而非互斥，这正是引入 Advisor 的初衷。

---

## 2026-08-28 · AI 协作文档体系建立

**改动**：新增 `CHANGELOG.md`（本文件），`AGENTS.md` 增加「AI 协作规范」「已知坑」「变更记录」章节。

**为什么这么设计**：
- `AGENTS.md` 定位为**稳定说明书**（变化慢），变更流水账独立到 `CHANGELOG.md`（变化快），
  避免 AGENTS.md 膨胀成日志噪音后淹没关键架构约定
- 采用 `AGENTS.md` 而非 `CLAUDE.md`：前者是跨工具事实标准（Codex / Cursor / Copilot / Devin 均支持），
  后者绑定单一厂商

---

## 2026-08-28 之前 · Hermes 主导的 P0-P3 优化

由其他 AI 助手（hermes）完成，具体改动见 git 历史。要点：

- **P0**：`SpringAiConfig` 通过 `defaultSystem` 固化分析规则（角色 + 5 条规则 + 输出格式）
- **P1**：新增 `AnalysisPromptTemplate`，Prompt 模板化，与业务逻辑解耦
- **P2**：新增 `AnalysisRuleAdvisor`（`CallAdvisor`），动态注入时间上下文
- **P3**：新增 `AnalysisHistoryRepository` + `schema-analysis-history.sql`，
  分析结果持久化到文件，下次分析自动注入上期结论做跨期对比
- 新增前端 `static/index.html`（Vue2 + Element UI + ECharts + Axios，纯静态免构建）
- 新增 `application-datasource.yml`（数据库直连配置模板，未启用）
- `pom.xml` 增加 `spring-boot-starter-json`
