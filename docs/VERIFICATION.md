# 发布验证记录（2026-07-18）

## 自动化结果

| 范围 | 结果 |
|---|---|
| Java | 13 tests，0 failure，0 error；含 H2 闭环、禁用旧令牌、健康检查和 OpenAPI |
| Python | 11 passed；Embedding 使用确定性离线替身 |
| 前端 | 5 tests passed；覆盖管理员路由与 SSE 分帧/中断 |
| 前端静态检查 | 通过 |
| 前端生产构建 | 通过；Ant Design 分包约 920 KB，保留性能警告 |
| Java 打包 | `clean package` 已通过 |
| Compose | YAML 完整解析，服务顺序为 AI、MySQL、后端、前端 |
| 配置安全 | JWT、内部回调令牌和 DashScope Key 均改为运行时必填 |

## 已验证的关键契约

- 普通用户直接访问管理员接口返回 403；前端管理员路由也会转到问答页。
- 管理员禁用账号后，该账号已签发的旧 JWT 立即失效。
- `/api/health` 无需登录并返回 `UP`；`/v3/api-docs` 可生成 OpenAPI 文档。
- SSE 客户端能跨网络分块解析 `meta`、`token`、`done`，无结束事件时报告连接中断。
- Python 回调只允许配置主机的固定路径，检查 HTTP 状态；文档删除具有幂等基础。
- Compose 仅发布 80 端口，内部服务使用命名网络；四个服务均有健康检查和日志轮转。

## 环境阻塞

- Docker CLI/Compose 已安装，但本机 Docker 引擎未运行，无法执行镜像构建与整栈启动。
- Codex 内置浏览器明确拒绝访问本地开发地址，无法保存本轮运行态 UI 截图；未绕过限制。
- 没有可用于验收的真实 DashScope API Key，因此没有执行真实 Embedding/LLM 调用。

## 尚待人工/真实环境验收

1. `docker compose up --build` 后四服务全部 healthy，访问 `http://localhost`。
2. 管理员依次上传 TXT、MD、PDF、DOC、DOCX，状态完成且切片数大于 0。
3. 用真实问题验证向量召回、流式答案、来源卡片、历史恢复和停止生成。
4. 保存登录页、普通用户问答、管理员用户管理、知识库和带引用答案的桌面/移动截图。

当前总判定：**C（代码基线显著改善，但真实整栈与 UI 证据仍受环境阻塞）**。
