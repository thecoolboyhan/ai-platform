name: Feature request

description: 提出新功能
title: "[Feature]: "
labels: ["enhancement"]
assignees:
  - thecoolboyhan

body:
  - type: markdown
    attributes:
      value: |
        ## 感谢提出新功能建议！

  - type: textarea
    id: problem
    attributes:
      label: 相关痛点
      description: 这个功能解决了什么问题？
      placeholder: "描述你遇到的痛点..."
    validations:
      required: true

  - type: textarea
    id: solution
    attributes:
      label: 建议方案
      description: 你建议如何实现？
      placeholder: "描述你的解决方案..."
    validations:
      required: true

  - type: textarea
    id: alternative
    attributes:
      label: 替代方案
      description: 是否有其他替代方案？
      placeholder: "描述其他可能的方案..."
    validations:
      required: false

  - type: textarea
    id: context
    attributes:
      label: 补充信息
      description: 其他相关上下文
      placeholder: "截图、链接、参考等..."
    validations:
      required: false

  - type: checkboxes
    id: checklist
    attributes:
      label: 确认事项
      options:
        - label: 我已搜索现有 Issue，确认无重复
          required: true
