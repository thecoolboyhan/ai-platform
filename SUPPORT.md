# 支持

## 如何提问

1. **搜索已有 Issue**：查看是否已有类似问题
2. **使用 Issue 模板**：按模板提供必要信息
3. **提供复现步骤**：确保问题可复现

## 常见问题

### 启动失败

- 确认 Ollama 已启动：`curl http://localhost:11434/api/tags`
- 确认 billing 项目已启动
- 查看日志：`./mvnw spring-boot:run`

### AI 分析返回空

- 检查 System Prompt 是否被覆盖（不要使用 `augmentSystemMessage(String)`）
- 确认模型输出格式正确
- 查看 `CHANGELOG.md` 已知坑

### Preview 特性报错

- 运行期必须加 `--enable-preview`
- 编译期 Maven 已配置，无需手动加

## 其他支持渠道

- [GitHub Discussions](https://github.com/thecoolboyhan/ai-platform/discussions)（讨论区）
- 项目所有者：thecoolboyhan
