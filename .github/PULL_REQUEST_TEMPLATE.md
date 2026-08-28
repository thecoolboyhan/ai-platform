name: Pull request template

description: 提交 PR 时使用此模板
title: ""
labels: []
assignees:
  - thecoolboyhan

body:
  - type: markdown
    attributes:
      value: |
        ## 感谢提交 PR！

  - type: input
    id: related
    attributes:
      label: 相关 Issue
      description: 此 PR 修复或关联的 Issue 编号
      placeholder: "例如：#123"
    validations:
      required: false

  - type: textarea
    id: description
    attributes:
      label: 变更说明
      description: 此 PR 做了什么？为什么做这个变更？
      placeholder: "描述你的变更..."
    validations:
      required: true

  - type: textarea
    id: changes
    attributes:
      label: 变更内容
      description: 主要变更点列表
      render: markdown
    validations:
      required: true

  - type: textarea
    id: testing
    attributes:
      label: 测试
      description: 如何验证此变更？
      render: bash
    validations:
      required: true

  - type: checkboxes
    id: checklist
    attributes:
      label: 提交前确认
      options:
        - label: 代码已通过编译
          required: true
        - label: 已更新 CHANGELOG.md
          required: true
        - label: 已更新相关文档（如有）
          required: false
        - label: 遵循了项目编码规范
          required: true
