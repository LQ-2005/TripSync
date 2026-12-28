# TripSync｜本地部署与复现说明

[English](deployment.md) · **简体中文**

本文说明如何在本机从仓库复现 TripSync 的完整运行环境：MySQL、Mailpit、Open Liberty 后端与 Nginx 前端。文中不含任何真实账号、密码或密钥；所有敏感配置只写入本地 `.env`，不提交到仓库。

## 1. 环境要求

| 组件 | 版本 | 用途 |
|---|---|---|
| Docker Desktop 或 Docker Engine + Compose | Compose v2+ | 运行数据库、邮件、后端与网关容器 |
| Node.js | 20 或更高 | 构建 Vue 3 客户端 |
| JDK 与 Maven | JDK 17、Maven 3.9 或更高 | 仅在本机直接运行后端或执行单元测试时需要 |
| Git | 任意较新版本 | 克隆仓库 |

后端镜像由 `backend/Dockerfile` 在容器内用 Maven 构建，因此只做容器化运行时不要求本机安装 JDK 或 Maven。

## 2. 获取代码

```bash
git clone https://github.com/LQ-2005/TripSync.git
cd TripSync
```

## 3. 配置环境变量

复制示例文件并填写本机配置：

```bash
cp deploy/.env.example deploy/.env
cp frontend/.env.example frontend/.env
```

`deploy/.env` 用于数据库与后端。最少需要确认以下变量：

| 变量 | 说明 |
|---|---|
| `TRIPSYNC_DB_NAME`、`TRIPSYNC_DB_USER`、`TRIPSYNC_DB_PASSWORD`、`TRIPSYNC_DB_ROOT_PASSWORD` | 内置 MySQL 的库名与账号密码，示例中的 `change-me` 请替换为本机值 |
| `TRIPSYNC_PUBLIC_URL` | 浏览器访问前端所用的地址，用于生成邀请链接；默认 `http://localhost:8080`，改用本地端口覆盖时同步修改 |
| `TRIPSYNC_MAIL_*` | 默认指向内置 Mailpit（主机 `mail`、端口 `1025`、不认证）。要发真实邮件时改为真实 SMTP 中继，不要把授权码写入仓库 |
| `TRIPSYNC_LLM_BASE_URL`、`TRIPSYNC_LLM_API_KEY`、`TRIPSYNC_LLM_MODEL` | 可选的 OpenAI 兼容模型接口；留空时助手提示模型不可用。可继续手动排期或通过 API 指定 Java 基础规划 |
| `TRIPSYNC_AMAP_KEY` | 可选的高德开放平台 Web 服务 Key，用于地点搜索与驾车时间；留空时地点搜索返回 503，路线估算退回 A4 规则 |

`frontend/.env` 在构建时注入浏览器地图配置：

| 变量 | 说明 |
|---|---|
| `VITE_AMAP_JS_KEY` | 可选的高德 JS API 2.0 Key；留空或加载失败时地图透镜退回相对位置示意图 |
| `VITE_AMAP_JS_SECURITY` | 与浏览器 Key 配对的安全密钥 |

`.env` 已被 `.gitignore` 排除；请不要提交、截图或把真实值写进文档。

## 4. 构建并启动

首次启动先构建前端产物（Nginx 直接挂载 `frontend/dist`）：

```bash
cd frontend
npm ci
npm run build
cd ../deploy
docker compose -f compose.yaml up -d --build
```

后端等待 MySQL 就绪且一次性服务 `media-init` 执行成功。该服务为 Open Liberty 设置媒体卷根目录的属主和权限，不修改已有文件。应用启动时执行 Flyway 迁移，随后启动 Nginx。可用以下命令查看状态和日志。

```bash
docker compose -f compose.yaml ps
docker compose -f compose.yaml logs -f backend
```

默认访问地址：

| 服务 | 地址 |
|---|---|
| 应用前端 | `http://localhost:8080` |
| 后端接口 | `http://localhost:9080/api/v1` |
| Mailpit 邮件查看 | `http://localhost:8025` |
| MySQL | 容器网络内 `db:3306` |

若本机端口被占用，可使用本机端口覆盖：

```bash
docker compose -f compose.yaml -f compose.local.yaml up -d --build
```

此时前端为 `http://localhost:8081`、后端为 `http://localhost:9081`，需把 `deploy/.env` 的 `TRIPSYNC_PUBLIC_URL` 改为 `http://localhost:8081` 后重启后端。

本机覆盖文件使用 `!override` 替换端口映射。先执行 `docker compose -f compose.yaml -f compose.local.yaml config --quiet`。若本机 Compose 不支持该标签，可在端口空闲时使用基础文件或升级 Compose。

### 备用构建方式与冒烟测试

若宿主机已缓存 Maven 依赖，前端按上文构建，后端可改在宿主机打包。从仓库根目录使用 JDK 17 与 Maven 3.9 执行以下命令。此方式使用本地 WAR、JDBC 驱动及相同的 Open Liberty 运行镜像。

```bash
cd backend
mvn package
cd ../deploy
docker compose -f compose.yaml -f compose.prebuilt.yaml up -d --build
```

仅在使用内置 Mailpit 的隔离环境中运行冒烟测试。模型和高德配置留空，待后端就绪后从仓库根目录运行 `python tools/smoke_delivery.py`（Python 3.10 以上）。使用本机端口覆盖时加 `--web-port 8081`。每次执行都会创建两个测试账号和一场已发布旅行，请使用临时数据。脚本通过显式 API 请求核查 Java 规划。[交付证据](../delivery/README.zh-CN.md)

## 5. 首次使用与验证

1. 打开前端地址，用任意邮箱注册；邮箱验证码与密码重置邮件可在 Mailpit 的 `http://localhost:8025` 查看。
2. 登录后可创建旅行、生成邀请链接或搜索账号直接邀请成员、提交日期、创建提案、投票、安排日程并由组织者发布。系统没有预置账号。
3. 验证后端健康与数据库迁移：`docker compose -f compose.yaml logs backend` 中应出现 Flyway 成功与 Open Liberty 启动信息。
4. 验证未配置可选密钥时的降级：地点搜索提示不可用但可手动填写地点，助手提示模型未配置。可手动排期或通过 API 指定 Java 基础规划。

## 6. 更新与重置

- 修改后端源码后执行 `mvn clean package` 再重启；容器方式使用 `docker compose -f compose.yaml up -d --build backend` 重新构建。
- 修改前端源码或 `frontend/.env` 后重新执行 `npm run build`，Nginx 直接读取新的 `dist`。
- 重置数据：`docker compose -f compose.yaml down -v` 会删除数据库与媒体卷，下次启动重新执行迁移；只停容器可用 `down` 或 `stop`。

## 7. 常见问题

- 封面上传返回 413：确认使用仓库中的 `deploy/nginx.conf`（`client_max_body_size` 已设为 8m）。
- 地图空白或只有示意图：检查浏览器端 Key 与安全密钥是否配对，并确认已在修改 `frontend/.env` 后重新构建。
- 登录后接口返回 401：会话基于服务端 Cookie，重启后端后需要重新登录。
- 端口冲突：使用 `compose.local.yaml` 覆盖，或修改 `deploy/.env` 与端口映射。

- [实现说明](first-release.zh-CN.md) · [双语检查](../../tools/check_bilingual.py)
