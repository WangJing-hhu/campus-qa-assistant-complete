# 发布验证记录（2026-07-18）

## 自动化结果

| 范围 | 结果 |
|---|---|
| Java | 上一提交 13 tests 通过；本轮新增健康依赖检查、DOCX 预览与文件类型筛选后，当前受 Maven 下载网络限制，须由 Docker 构建复验 |
| Python | 11 passed；覆盖 PDF 页码元数据，Embedding 使用确定性离线替身 |
| 前端 | 6 tests passed；管理员路由 3 项、SSE 分帧/中断/Spring 无空格格式 3 项 |
| 前端静态检查 | `oxlint` 通过 |
| 前端生产构建 | 通过；Ant Design 分包约 920 KB，保留性能警告 |
| Java 打包 | `clean package` 已通过 |
| Compose | YAML 完整解析，服务顺序为 AI、MySQL、后端、前端 |
| 配置安全 | JWT、内部回调令牌和 DashScope Key 均改为运行时必填 |

## 已验证的关键契约

- 普通用户直接访问管理员接口返回 403；前端管理员路由也会转到问答页。
- 管理员禁用账号后，该账号已签发的旧 JWT 立即失效。
- `/api/health` 无需登录，只有 MySQL 与 FastAPI 同时可用才返回 `UP`，避免假健康。
- SSE 客户端能跨网络分块解析 `meta`、`sources`、`token`、`done`，并兼容 Spring `event:meta`/`data:{}` 无空格格式。
- PDF 使用 pypdf 主提取、PyMuPDF 回退，保存页码到向量元数据；扫描件、加密件和损坏件返回可读错误。
- Python 回调只允许配置主机的固定路径，检查 HTTP 状态；文档删除具有幂等基础。
- Compose 仅发布 80 端口，内部服务使用命名网络；四个服务均有健康检查和日志轮转。

## 环境阻塞

- Docker CLI/Compose 已安装，但当前 Codex 沙箱无权连接用户桌面的 Docker named pipe；需要用户终端执行整栈验收。
- Codex 内置浏览器安全策略明确拒绝访问 `127.0.0.1:5173`，无法保存本轮运行态 UI 截图；未绕过限制。
- 用户本机已配置真实 DashScope Key，但为避免泄露，本轮不读取或输出 `.env`；真实 Embedding/LLM 由 Docker 验收确认。

## 尚待人工/真实环境验收

1. `docker compose up --build` 后四服务全部 healthy，访问 `http://localhost`。
2. 管理员依次上传 TXT、MD、PDF、DOC、DOCX，状态完成且切片数大于 0。
3. 用真实问题验证向量召回、流式答案、来源卡片、历史恢复和停止生成。
4. 保存登录页、普通用户问答、管理员用户管理、知识库和带引用答案的桌面/移动截图。

当前总判定：**C（核心故障已修复并通过本地可执行检查，但新增 Java 代码、真实 Docker 整栈和运行态 UI 仍待本机验收）**。
