# 知识库资料

正式资料位于 `hhu-official/reviewed/`。这些 Markdown 均来自 `source-list.csv` 中的河海大学官方白名单页面，并经过正文长度、编码、来源元数据和人工审核状态检查。

- `source-list.csv`：50 条候选官方页面及审核状态。
- `reviewed-ids.txt`：本次明确审核通过的 20 条资料 ID。
- `reviewed/`：允许导入知识库的 Markdown 正文。
- `manifest.json`：内容哈希、来源、审核和导入状态。

`raw/` 与 `generated/` 是可重复生成的中间产物，不提交到 Git。未标记为 `APPROVED` 的资料不会被批量导入工具处理。
