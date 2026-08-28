# 贡献指南

感谢你对 AI 中台项目的关注！本指南帮助你快速上手。

## 项目定位

> **本项目是学习型项目**：业务功能是载体，掌握 Java / Spring 生态最新特性才是目的。

因此，贡献时应遵循：
- **优先使用现代特性写法**（record、sealed、结构化并发等）
- **在注释或 CHANGELOG 中说明"为什么用这个特性"**
- **不要为了"稳定/保守"而回避新特性**

## 技术栈

- JDK 25（支持 preview 特性）
- Spring Boot 4.1.1
- Spring AI 2.0.1
- Ollama (deepseek-r1:7b)
- Maven 3.9.16

## 快速开始

```bash
# 克隆仓库
git clone https://github.com/thecoolboyhan/ai-platform.git
cd ai-platform

# 编译
./mvnw clean package -DskipTests

# 启动
./mvnw spring-boot:run
```

## 开发规范

### 代码风格

- 使用 **record** 替代 POJO（DTO 层）
- 使用 **switch 表达式** 替代 if/else 类型判断
- 使用 **文本块 `"""`** 写多行字符串（Prompt、SQL 等）
- 使用 **@ConfigurationProperties + record** 绑定配置
- 使用 **声明式 HTTP Interface**（`@GetExchange`）替代硬编码 URL

### 提交规范

```
<type>: <subject>

- feat: 新功能
- fix: 修复 bug
- refactor: 重构
- docs: 文档更新
- test: 测试相关
- chore: 构建/工具相关
```

### 注释要求

新特性使用时，必须在代码注释或 CHANGELOG 中说明：
1. **为什么用这个特性**
2. **它解决了什么问题**

## 提交 PR

1. Fork 本仓库
2. 创建特性分支：`git checkout -b feat/xxx`
3. 提交变更：`git commit -m "feat: xxx"`
4. 推送：`git push origin feat/xxx`
5. 提交 Pull Request

## 问题反馈

- [Bug 报告](https://github.com/thecoolboyhan/ai-platform/issues/new?template=bug_report.md)
- [功能建议](https://github.com/thecoolboyhan/ai-platform/issues/new?template=feature_request.md)

## 学习资源

- [Java 25 新特性](https://openjdk.org/projects/jdk/25/)
- [Spring AI 文档](https://spring.ai/)
- [Ollama 文档](https://ollama.com/)
- [结构化并发 (JEP 505)](https://openjdk.org/jeps/505)
