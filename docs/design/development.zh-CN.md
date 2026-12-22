# 2.9 · 项目目录与开发规范

[English](development.md) · **简体中文**

**已通过 · 2026-12-23 · [详细设计总览](detailed-design.zh-CN.md)**

## 1. 建议目录

现有仓库包含文档、设计产物、证据及检查工具。下列为开发阶段目标目录，应用构建尚未落地。

~~~text
TripSync/
  AGENTS.md
  AI4SE/                  log, summaries, commits/
  docs/
    requirements/
    design/               diagrams/, schema.sql, openapi.json, prototype.html
  backend/
    pom.xml
    mvnw, mvnw.cmd, .mvn/
    src/main/java/edu/cst3492/tripsync/
      account/ trip/ membership/ availability/ proposal/ voting/
      itinerary/ planning/ review/ collaboration/ geography/ admin/
      shared/             errors, clock, request context
    src/main/resources/   META-INF/, db/migration/
    src/main/liberty/config/server.xml
    src/test/java/edu/cst3492/tripsync/
  frontend/
    package.json, package-lock.json, vite.config.ts
    src/
      app/                router, layouts, startup
      features/           routes, components, stores, api
      shared/             forms, errors, http, dates
    tests/                unit/, e2e/
  deploy/                 compose.yaml, nginx/, env.example
  tools/                  check_bilingual.py
  .github/workflows/      checks.yml, delivery.yml
~~~

## 2. 开发约定

- Java 功能模块按需使用 api、application、domain、persistence 分包。领域计算不直接依赖 HTTP、SQL、全局时钟或真实服务。注入 Clock 和外部接口。跨模块通过应用契约调用，共享工具仅放通用能力。
- Java 类采用 PascalCase、方法 camelCase、常量 UPPER_SNAKE_CASE，接口资源、服务、仓储分别用 Resource、Service、Repository 后缀。SQL 用 snake_case，JSON 用 camelCase，Vue 组件用 PascalCase，组合函数用 useXxx。契约、Java、TypeScript 枚举一致。统一 UTF-8 和 LF。
- 路由守卫负责导航，Java 再次鉴权。统一 HTTP 客户端发送会话、CSRF、版本与请求键。表单状态和轮询数据分离。错误定位字段并保留未提交输入。测试、截图、提示词和日志不含正式密钥或私人旅行数据。
- 明确区分绝对时刻与当地端点。迁移依次用 V001__identity.sql、V002__trips.sql 等唯一版本。已在共享数据执行的迁移不再修改。由应用导出 OpenAPI，公开字段变动前与已确认的契约核对。

## 3. 提交与审核流程

1. 标明需求、规则和验收场景。Codex 改动使用短期分支，如 codex/m07-conflict-check。每次聚焦单个改动，例如 `feat(itinerary): reject overlapping visits`。契约变动同时关联设计修订。
2. 兼顾正常及拒绝路径。规则用 JUnit 和 Mockito，事务用 MySQL Testcontainers，状态用 Vitest，用户流程用 Playwright。固定时钟，使用合成外部输入。正式运行结果与设计检查分开，说明未执行场景。
3. 审查数据归属、错误码、过期版本、时间、可访问性和回退。按 [AI4SE 指南](../../AI4SE/README.zh-CN.md)记录关键对话、团队决定、测试证据及工作提交。双语文档同步维护。模型仅以 PUML 为可编辑来源，同步生成 SVG 预览。

## 4. 本地检查

~~~powershell
python tools/check_bilingual.py
python docs/requirements/check.py
python docs/design/check.py
python docs/design/check_detail.py
git diff --check
~~~

应用构建落地后，在 backend 用 Maven Wrapper 执行 verify，在 frontend 执行 npm ci、类型检查、测试及生产构建。部署另行授权。实际部署并通过冒烟测试后才计完整 CI/CD。
