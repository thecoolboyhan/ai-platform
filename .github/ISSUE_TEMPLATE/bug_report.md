name: Bug report

description: 报告 Bug
title: "[Bug]: "
labels: ["bug"]
assignees:
  - thecoolboyhan

body:
  - type: markdown
    attributes:
      value: |
        ## 感谢报告 Bug！

        请按以下模板填写，帮助快速定位问题。

  - type: input
    id: version
    attributes:
      label: 版本
      description: 使用的 ai-platform 版本
      placeholder: "例如：0.0.1-SNAPSHOT"
    validations:
      required: true

  - type: input
    id: jdk
    attributes:
      label: JDK 版本
      description: 使用的 JDK 版本
      placeholder: "例如：GraalVM CE 25.0.2"
    validations:
      required: true

  - type: textarea
    id: describe
    attributes:
      label: 问题描述
      description: 清晰简洁地描述问题
      placeholder: "描述你遇到的问题..."
    validations:
      required: true

  - type: textarea
    id: reproduce
    attributes:
      label: 复现步骤
      description: 如何复现该问题
      render: bash
      placeholder: |
        1. 启动 billing 项目
        2. 启动 ai-platform
        3. 调用 POST /api/analysis/dashboard
        4. 观察结果
    validations:
      required: true

  - type: textarea
    id: expected
    attributes:
      label: 预期行为
      description: 你期望看到的结果
      placeholder: "描述你期望的行为..."
    validations:
      required: true

  - type: textarea
    id: actual
    attributes:
      label: 实际行为
      description: 实际看到的结果
      placeholder: "描述你实际看到的结果..."
    validations:
      required: true

  - type: textarea
    id: logs
    attributes:
      label: 日志
      description: 相关日志输出（如有）
      render: text
    validations:
      required: false

  - type: textarea
    id: environment
    attributes:
      label: 环境信息
      description: 操作系统、Ollama 版本等
      render: text
    validations:
      required: false

  - type: checkboxes
    id: checklist
    attributes:
      label: 确认事项
      options:
        - label: 我已搜索现有 Issue，确认无重复
          required: true
        - label: 我提供了复现步骤
          required: true
