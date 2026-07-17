# 原协作仓库审计报告

审计基线：`WangJing-hhu/campus-practice-group9`，检查时间 2026-07-18。原仓库全程只读，本报告中的修复仅进入独立完整版本。

## 主要问题

1. `dev/day5` 当时已包含聊天前端和数据层，但缺少可运行的 `ChatController` 与 `RagService` 主链路。
2. PR #28 将 JWT 放行路径误改为不存在的 `/api/auth/login`，会使真实 `/api/user/login` 和注册接口被拦截，因此不能原样合并。
3. Python 单元测试直接请求 DashScope，导致离线、无 Key 或受限网络环境全部误判失败。
4. MySQL JDBC 参数使用 `characterEncoding=utf8mb4`，驱动会报不支持的 Java 字符集；应使用 `UTF-8`。
5. Java 与 Python 默认上传目录不一致，文档可能上传成功但 Python 找不到文件。
6. `.doc` 在前端允许上传，却没有完整转换链路。
7. Python `/process` 没有稳定保存 `file_name`，来源卡片无法可靠显示原文件名。
8. Python 回调没有检查 HTTP 状态，Java 返回 401/500 时可能被静默忽略。
9. 回调接口若直接走用户 JWT 会把内部令牌误当用户令牌解析；若完全放行又缺少保护。
10. 文档替换先删旧文件再保存新文件，失败时可能丢失原文档。
11. 原 README 已被大量 `?` 破坏，且同时描述早期 FastAPI Demo 与后期 Spring Boot 主链路，运行入口不清晰。
12. 官网资料模块只有候选清单和少量样例，没有“审核通过后才导入”的强制门槛。

## 独立版本中的修复

- 恢复真实登录、注册、健康检查和回调路径；回调采用专用令牌与常量时间比较。
- 补齐同步/流式 RAG、无来源拒答、问答状态、历史恢复和来源贯通。
- DOC 使用 POI 转临时 TXT，且始终清理；新增 Markdown 全链路支持。
- 统一共享上传目录、修复 JDBC 编码、增加 H2 自动化测试配置。
- 文档替换改为先保存新文件、数据库更新成功后再删除旧文件。
- FAISS 增加维度检查和向量 ID 元数据索引。
- 官网模块落地 20 篇审核 Markdown，并阻止未审核资料批量导入。

## 原仓库分支清理建议

在 PR #24、#28 最终处理完毕后再清理。建议保留：`main`、`dev/day4`、`dev/day5`、`backup/teacher-demo-20260716`。`dev/day2` 可作为阶段归档保留。

确认对应 PR 已合并或内容已被新实现替代后，可删除：

- `feat/day4-backend-doc-data`
- `feat/day4-backend-process`
- `feat/day4-document-process-clean`
- `feat/day4-document-process-clean2`
- `feat/day4-frontend-upload`
- `feat/day5-ai-retrieval`
- `feat/day5-backend-chat-data`
- `feat/day5-frontend-chat-core`

其中 `feat/day5-backend-chat-data` 在 PR #24 关闭/合并前不得删除；`feat/day4-document-process-clean2` 在 PR #28 关闭/合并前不得删除。删除远程分支不会删除已经合入目标分支的代码。
