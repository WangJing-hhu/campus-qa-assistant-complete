# 发布验证记录（2026-07-18）

## 已通过

| 范围 | 命令/方式 | 结果 |
|---|---|---|
| Java | Maven + H2 隔离测试 | 11 tests，0 failure，0 error |
| Python | pytest，离线模拟 Embedding | 11 passed |
| 前端 | oxlint | 通过 |
| 前端 | TypeScript + Vite production build | 通过 |
| 官网数据 | 白名单数据集验证 | 20/20 审核 Markdown 合格 |
| 批量导入 | `import_to_kb.py --dry-run` | 20 个文件全部可导入 |
| 配置 | JSON 与 Compose YAML 解析 | 通过 |
| 安全 | API Key/密钥模式扫描 | 未发现真实密钥 |

## 环境限制

- 当前电脑没有安装 Docker，因此 Compose 文件完成了静态解析，但没有在本机执行容器构建。
- 当前环境没有设置 `DASHSCOPE_API_KEY`，因此没有调用真实 Embedding 与 LLM；相关单元测试使用确定性的离线向量替身，避免测试依赖网络。
- 官网白名单采集实际执行成功 49/50；`hhu-023` 返回 HTTP 412，已保持未审核、未入库。

真实联调只需按 `docs/RUNBOOK.md` 配置 MySQL、共享上传目录、内部令牌和 DashScope Key，再执行 20 篇资料的批量导入。
