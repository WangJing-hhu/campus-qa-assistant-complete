# 运行与验收手册

## 启动前检查

1. MySQL 8 已启动并执行 `deploy/mysql/001_schema.sql`。
2. Java 与 Python 使用完全相同的 `AI_CALLBACK_TOKEN`。
3. Java 的 `AI_BASE_URL` 指向 Python，Python 的回调白名单包含 Java 主机名。
4. Java 与 Python 的 `UPLOAD_DIR` 指向同一实际目录或同一 Docker volume。
5. 需要真实 Embedding/问答时设置 `DASHSCOPE_API_KEY`；不得写入源码。

## 最小验收顺序

1. 注册普通用户、登录并确认 JWT 生效。
2. 管理员登录，验证用户分页、编辑、禁用和删除保护。
3. 分别上传 TXT、MD、PDF、DOC、DOCX，状态最终为 `COMPLETED` 且 `chunkCount > 0`。
4. 验证文档预览、下载、替换、删除和失败重试。
5. 导入 `knowledge-base/hhu-official/reviewed` 中的 20 篇资料。
6. 提问“河海大学的历史沿革是什么”，检查回答、`[1]` 引用和官网来源卡片。
7. 提问知识库完全无关的问题，确认不调用 LLM，返回固定拒答且 sources 为空。
8. 使用流式问答并主动停止，记录状态应为 `INTERRUPTED`。
9. 刷新页面，问题、完整/部分回答、来源顺序和状态均可恢复。
10. 用户 A 尝试访问用户 B 的会话或记录，应返回 403、404 或统一无权限错误，不得泄露内容。

## 已知外部依赖

- DashScope 是真实 Embedding 和 LLM 的外部依赖；无 Key 时，代码构建和离线测试可通过，但真实向量化和有来源问答无法完成。
- Docker Compose 已提供，但需要本机先安装 Docker Desktop。
- 部分官网可能返回反爬状态；采集脚本会记录失败，不会伪造正文。
