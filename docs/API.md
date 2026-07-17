# 核心接口约定

## 用户和管理

- `POST /api/user/register` 注册
- `POST /api/user/login` 登录
- `GET /api/users` 管理员分页查询用户
- `POST /api/users` 管理员创建用户
- `PUT /api/users/{id}` 管理员编辑用户
- `PATCH /api/users/{id}/status` 启用或禁用
- `DELETE /api/users/{id}` 删除用户

## 知识库

- `POST /api/doc/upload` 上传并异步处理
- `GET /api/doc/list` 文档列表
- `GET /api/doc/{id}` 文档详情
- `PUT /api/doc/{id}` 更新标题、来源信息或替换文件
- `DELETE /api/doc/{id}` 删除文档和向量
- `POST /api/doc/{id}/retry` 失败重试
- `GET /api/doc/{id}/preview` 公开预览
- `GET /api/doc/{id}/download` 公开下载
- `POST /api/doc/callback` Python 内部状态回调

Java 调 Python `/process` 时传递 `file_name` 和完整官网来源元数据。Java → Python 使用 `X-Internal-Token`，Python → Java 回调使用 `Authorization: Bearer`。

## 问答

- `POST /api/chat` 同步问答
- `POST /api/chat/stream` SSE 流式问答
- `GET /api/conversations` 会话列表
- `GET /api/conversations/{id}` 历史详情
- `PUT /api/conversations/{id}` 重命名
- `DELETE /api/conversations/{id}` 删除会话

流式接口使用 `POST + fetch + ReadableStream`，事件格式：

```text
event: meta
data: {"conversationId":12,"recordId":36,"sources":[]}

event: token
data: {"text":"河海大学"}

event: done
data: {"recordId":36}
```

异常时发送独立的 `error` 事件，不会在正常 `done` 后重复发送。
