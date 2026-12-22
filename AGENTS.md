# TripSync | Bilingual documentation · 双语文档维护

- Maintain project documentation in English (`name.md`) and Simplified Chinese (`name.zh-CN.md`) side by side, including new stages, AI4SE logs and report drafts. Update both in the same change. Use the English version for assessment.
- 后续阶段的项目文档、AI4SE 日志和报告草稿均须成对维护。英文正式版用 `name.md`，简体中文审核版用同目录下的 `name.zh-CN.md`。任一语言有变动时，在同一次修改中同步另一版。
- Link each page to its counterpart and use same-language links within the documentation. Preserve IDs, numerical constraints, approval status, original quotes and evidence paths. Keep raw diffs, logs, code and commands intact. Label any translated output separately.
- 每页提供语言切换链接，正文优先链接同语言页面。保持编号、数值约束、审批状态、原始引文和证据路径一致。原始补丁、运行日志、代码及命令保留原文，译文另存。
- Run `python tools/check_bilingual.py` after changes. Review both versions for meaning, especially permissions, negations and pending decisions. For requirements run `python docs/requirements/check.py` as well.
- 修改后运行上述双语检查，人工核对权限、否定条件和待确认决定的含义。涉及需求时同时运行需求检查。
