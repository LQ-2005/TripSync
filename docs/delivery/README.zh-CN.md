# TripSync｜交付验证

[English](README.md) · **简体中文**

**2026-12-28 · 本地候选版本** · [部署指南](../implementation/deployment.zh-CN.md) · [验收矩阵](acceptance-matrix.zh-CN.md) · [AI4SE 日志](../../AI4SE/log.zh-CN.md)

## 验证范围

应用来自 [545420c](../../AI4SE/commits/545420c3f08a6b265a06ecd475593091613c05f4.txt) 的干净导出，首版实现见 [575c11c](../../AI4SE/commits/575c11cc334b4684429f63b476a538e776d7aaf5.txt)。交付阶段增加了备用打包方式、端口映射修正、可执行冒烟脚本及文档。两套环境分别使用独立 MySQL 和媒体卷、测试账号、本地 Mailpit 与回环地址。未使用真实模型、地图密钥或外部 SMTP 凭据。

| 检查 | 实测结果 | 证据 |
| --- | --- | --- |
| 干净构建 | Node 24.15.0、npm 11.12.1、JDK 17、Maven 3.9.16。前端依赖安装、类型检查、生产构建成功。宿主机 Maven 离线打包通过 63 项测试。 | [单测输出](evidence/unit.txt) |
| 标准容器构建 | Docker 29.6.1、Compose 5.3.0。首次构建中断后，重试原 Dockerfile 成功。运行 Nginx、Liberty、MySQL 8.4.13 和 Mailpit，网页、接口、收件箱的宿主机端口分别为 38081、39081、38025。 | [15 项通过](evidence/standard-smoke.txt) |
| 宿主机预构建 WAR | 备用 Dockerfile 使用宿主机 WAR 与 MySQL 驱动。对应端口为 28081、29081、28025。 | [15 项通过](evidence/smoke-final.txt) |
| 存储与界面 | 两个全新数据库均完成 V001 至 V008 迁移。Edge 在预构建环境中成功显示登录表单。 | [迁移标志](evidence/migrations.txt) · [浏览器](evidence/browser.txt) |
| 接口目录 | 运行时 JSON 和界面均返回 HTTP 200。设计遗漏 GET /trips/{trip}/restrictions，实测组织者得到空列表，普通成员返回 403。补齐后 85 个方法与路径组合均匹配。本次未比对数据结构是否完全等价。 | [运行时记录](evidence/openapi.txt) · [差异](evidence/comparison.json) · [目录](../design/api.zh-CN.md) |

## 复现与解读

按部署指南操作，仅在隔离的临时环境运行[冒烟脚本](../../tools/smoke_delivery.py)。脚本注册两名用户，验证邀请加入、两人投票、模型缺失时显式请求 Java 规划、预览与确认应用、发布权限及退出登录。两轮均执行同一组 15 项检查。通过 Compose 配置输出另行验证本机端口覆盖，网页和接口仅保留 8081 与 9081。

## 提交准备情况

- 源码与 AI4SE 证据已可供审核。[验收总结](../implementation/acceptance-summary.zh-CN.md)记录了 13 项专项通过。矩阵另列 62 项需逐项核对证据的场景，全部 75 项仍待团队签收。
- 英文报告 PDF 需依次涵盖团队资料、已实现功能、含界面截图的用户手册与部署说明、架构和存储、工程亮点、五阶段 AI4SE 及其他技术信息。需与团队核对姓名、学号及联系方式。
- 英文答辩幻灯片导出为 PDF，首页列出项目名称和所有成员姓名及学号。问答前的演示应控制在 20 分钟内。
- 最终 ZIP 中，源码和证据放在 `source/`，两份 PDF 放在 `documents/`。当前源码包是中间交付物，尚未提交 Canvas。
