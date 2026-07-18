# 澜知·河海校园智能知识平台

这是一个基于真实知识库的校园 RAG 问答系统，完整覆盖课程 Day1—Day5 的用户体系、知识库管理、异步向量化、检索增强生成、流式回答、来源展示和历史恢复要求。项目由 React、Spring Boot、FastAPI、MySQL、FAISS 与 DashScope 组成。

> 本仓库是从小组协作仓库独立整理、修复和增强的完整版本，不会反向修改原协作仓库。

## 已实现功能

- 用户注册、登录、BCrypt 密码散列、JWT 鉴权、角色和用户管理
- PDF、DOC、DOCX、TXT、Markdown 上传、真实进度、预览、下载、替换、筛选、批量删除和失败重试
- DOC 由 Java/Apache POI 转为受控临时 TXT，再交给 Python 处理
- 文档异步提取、切分、Embedding、FAISS 入库和状态回调
- 同步问答与 `POST + fetch + ReadableStream` 的 SSE 流式问答
- `meta → sources → token → done/error` 标准事件，兼容 Spring SSE 无空格帧并支持停止生成
- TopK 检索、阈值过滤、上下文构造和 `[1][2]` 来源编号
- 无有效来源时不调用大模型，固定回答“根据现有资料，暂未找到相关信息。”
- 会话创建、重命名、删除、历史恢复和用户数据隔离
- 来源卡片展示官网链接、站点、发布日期、审核状态和相似度
- 官网离线白名单采集、清洗、审核、Markdown 发布与批量导入
- 20 篇已审核河海大学官网资料，另有 30 条候选页面等待审核

## 系统链路

```mermaid
flowchart LR
    U["React 用户界面"] -->|JWT / SSE| J["Spring Boot 业务服务"]
    J -->|X-Internal-Token| P["FastAPI AI 服务"]
    P --> F["FAISS 向量索引"]
    J --> M["MySQL 用户、文档与会话数据"]
    J -->|有有效来源时| L["DashScope 大模型"]
    O["河海大学官网白名单"] --> C["离线抓取与清洗"]
    C --> R["人工审核 Markdown"]
    R --> J
    P -->|Bearer 内部令牌回调| J
```

## 最快启动：Docker Compose

要求：Docker Desktop、可用的 DashScope API Key。

```powershell
Copy-Item .env.example .env
# 编辑 .env，至少设置四个密钥/密码项
docker compose up --build
```

打开 <http://localhost>。默认管理员账号：

```text
用户名：admin
密码：admin123
```

首次登录后请立即修改默认密码。MySQL、AI 服务和 Java 后端仅通过 Compose 内部网络互通，不直接暴露到宿主机。

## 本机开发启动

### 1. MySQL

创建数据库并执行：

```text
deploy/mysql/001_schema.sql
```

### 2. Python AI 服务

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
$env:DASHSCOPE_API_KEY="你的 Key"
$env:AI_CALLBACK_TOKEN="与 Java 完全一致的随机令牌"
uvicorn ai_service.main:app --reload --port 8000
```

### 3. Java 服务

```powershell
cd backend
$env:DB_PASSWORD="MySQL 密码"
$env:JWT_SECRET="至少 32 位随机字符串"
$env:AI_CALLBACK_TOKEN="与 Python 完全一致的随机令牌"
$env:DASHSCOPE_API_KEY="你的 Key"
.\mvnw.cmd spring-boot:run
```

### 4. 前端

```powershell
cd frontend
npm ci
npm run dev
```

访问 <http://localhost:5173>。

## 导入真实官网资料

仓库已经提交 20 篇审核通过的 Markdown。服务启动并取得管理员 JWT 后执行：

```powershell
python scripts\hhu_crawler\validate_dataset.py
$env:JWT_TOKEN="管理员登录得到的 JWT"
python scripts\hhu_crawler\import_to_kb.py --dry-run
python scripts\hhu_crawler\import_to_kb.py
```

采集流程固定为：官网公开页面 → 白名单抓取 → 正文清洗 → 人工审核 → Markdown 发布 → 上传与 Embedding → FAISS → 回答来源展示。用户提问时不会实时爬取网页。

## 自动化验证

```powershell
# Python：离线模拟 Embedding，不依赖 API Key
cd ai-service
.\.venv\Scripts\python.exe -m pytest -q

# Java：H2 隔离测试
cd ..\backend
.\mvnw.cmd test

# 前端
cd ..\frontend
npm run test
npm run lint
npm run build
```

## 目录说明

```text
frontend/                   React 前端
backend/                    Spring Boot 主业务服务
ai-service/                 FastAPI + Embedding + FAISS
deploy/mysql/               完整数据库初始化脚本
knowledge-base/hhu-official 官网白名单、清单和审核资料
scripts/hhu_crawler/        离线采集、清洗、审核、导入工具
docs/                       架构、接口、审计和运行文档
```

课程早期 Demo、网页快照和个人过程材料已从独立产品仓库中排除，避免与最终 Spring Boot + FastAPI 主链路混淆。

## 安全说明

- 不要提交 `.env`、API Key、真实数据库密码或生产 JWT 密钥。
- Java → Python 使用 `X-Internal-Token`；Python → Java 回调使用 `Authorization: Bearer`。
- `/api/doc/callback` 绕过用户 JWT，但必须通过独立内部令牌校验。
- 文档路径限制在共享上传目录；旧版 DOC 临时文件成功、失败或超时后都会清理。
- 公开预览和下载只针对本项目明确要求的公开知识库资料；管理操作仍需管理员权限。

更多信息见 [运行手册](docs/RUNBOOK.md)、[接口约定](docs/API.md)、[验证记录](docs/VERIFICATION.md) 和 [原仓库审计报告](docs/ORIGINAL_REPOSITORY_AUDIT.md)。
