import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Button, Dropdown, Empty, Input, message, Spin, Tag } from 'antd'
import {
  CopyOutlined,
  DeleteOutlined,
  EditOutlined,
  FileSearchOutlined,
  MessageOutlined,
  MoreOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  SendOutlined,
  StopOutlined,
} from '@ant-design/icons'
import { useAuthStore } from '../../store/auth'
import {
  deleteConversation,
  getConversationDetail,
  getConversations,
  sendChatStream,
  updateConversationTitle,
} from '../../api/chat'
import { useChatStream } from '../../hooks/useChatStream'
import type { ChatSource, Conversation, StreamMeta } from '../../types/chat'
import '../../styles/chat.css'

interface MessageItem {
  role: 'user' | 'assistant'
  content: string
  sources?: ChatSource[]
  recordId?: number
  model?: string
  latencyMs?: number
  status?: string
}

const SUGGESTIONS = [
  '河海大学的校训是什么？',
  '知识库中有哪些校园办事资料？',
  '请概括最新上传文档的主要内容',
]

export function ChatPage() {
  const { isLoggedIn } = useAuthStore()
  const [conversations, setConversations] = useState<Conversation[]>([])
  const [activeConversationId, setActiveConversationId] = useState<number | null>(null)
  const [convPage, setConvPage] = useState(1)
  const [convTotal, setConvTotal] = useState(0)
  const [convLoading, setConvLoading] = useState(false)
  const [conversationKeyword, setConversationKeyword] = useState('')
  const [messages, setMessages] = useState<MessageItem[]>([])
  const [sending, setSending] = useState(false)
  const [streamingText, setStreamingText] = useState('')
  const [streamingSources, setStreamingSources] = useState<ChatSource[]>([])
  const [streamModel, setStreamModel] = useState('qwen-plus')
  const [error, setError] = useState<string | null>(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [draft, setDraft] = useState('')

  const messagesEndRef = useRef<HTMLDivElement>(null)
  const mounted = useRef(true)
  const currentConversationId = useRef<number | null>(null)
  const { startStream, stopStream } = useChatStream()

  useEffect(() => () => { mounted.current = false }, [])
  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, streamingText])

  const loadConversations = useCallback(async (page = 1, keyword = '') => {
    setConvLoading(true)
    try {
      const result = await getConversations({ page, size: 20, keyword: keyword || undefined })
      if (!mounted.current) return
      setConversations(result.records ?? [])
      setConvTotal(result.total ?? 0)
      setConvPage(result.current ?? page)
    } finally {
      if (mounted.current) setConvLoading(false)
    }
  }, [])

  useEffect(() => { void loadConversations(1) }, [loadConversations])

  const loadConversationDetail = useCallback(async (id: number) => {
    setDetailLoading(true)
    setError(null)
    try {
      const detail = await getConversationDetail(id)
      if (!mounted.current) return
      const next: MessageItem[] = []
      for (const record of detail.records ?? []) {
        if (record.question) next.push({ role: 'user', content: record.question, recordId: record.id })
        if (record.answer || record.status !== 'COMPLETED') {
          next.push({
            role: 'assistant',
            content: record.answer || record.errorMessage || '本次回答未能完成',
            sources: record.sourceDocs || [],
            recordId: record.id,
            model: record.model,
            latencyMs: record.latencyMs,
            status: record.status,
          })
        }
      }
      setMessages(next)
      setActiveConversationId(id)
      currentConversationId.current = id
    } finally {
      if (mounted.current) setDetailLoading(false)
    }
  }, [])

  const handleNewChat = useCallback(() => {
    stopStream()
    setMessages([])
    setActiveConversationId(null)
    currentConversationId.current = null
    setStreamingText('')
    setStreamingSources([])
    setError(null)
    setDraft('')
  }, [stopStream])

  const handleSend = useCallback(async (rawQuestion: string) => {
    const question = rawQuestion.trim()
    if (!question || sending) return
    setDraft('')
    setError(null)
    setSending(true)
    setStreamingText('')
    setStreamingSources([])
    setMessages((previous) => [...previous, { role: 'user', content: question }])

    let fullAnswer = ''
    let sources: ChatSource[] = []
    let model = 'qwen-plus'
    await startStream(
      (signal) => sendChatStream({ question, conversationId: currentConversationId.current ?? undefined }, signal),
      {
        onMeta: (meta: StreamMeta) => {
          model = meta.model || model
          setStreamModel(model)
          sources = meta.sources || []
          setStreamingSources(sources)
          if (!currentConversationId.current && meta.conversationId) {
            currentConversationId.current = meta.conversationId
            setActiveConversationId(meta.conversationId)
            void loadConversations(1, conversationKeyword)
          }
        },
        onSources: (nextSources) => { sources = nextSources; setStreamingSources(nextSources) },
        onToken: (text) => { fullAnswer += text; setStreamingText(fullAnswer) },
        onDone: (recordId) => {
          if (!mounted.current) return
          setMessages((previous) => [...previous, { role: 'assistant', content: fullAnswer, sources, recordId, model, status: 'COMPLETED' }])
          setSending(false)
          setStreamingText('')
          setStreamingSources([])
          void loadConversations(1, conversationKeyword)
        },
        onError: (reason) => {
          if (!mounted.current) return
          setSending(false)
          setError(reason)
          if (fullAnswer) setMessages((previous) => [...previous, { role: 'assistant', content: fullAnswer, sources, model, status: 'INTERRUPTED' }])
          setStreamingText('')
          setStreamingSources([])
        },
      },
    )
  }, [conversationKeyword, loadConversations, sending, startStream])

  const handleStop = useCallback(() => {
    stopStream()
    setSending(false)
    if (streamingText) {
      setMessages((previous) => [...previous, { role: 'assistant', content: streamingText, sources: streamingSources, model: streamModel, status: 'INTERRUPTED' }])
    }
    setStreamingText('')
    setStreamingSources([])
  }, [stopStream, streamModel, streamingSources, streamingText])

  const handleDeleteConversation = useCallback(async (id: number) => {
    await deleteConversation(id)
    message.success('会话已删除')
    if (id === activeConversationId) handleNewChat()
    await loadConversations(convPage, conversationKeyword)
  }, [activeConversationId, convPage, conversationKeyword, handleNewChat, loadConversations])

  const handleRename = useCallback(async (id: number, oldTitle: string) => {
    const title = window.prompt('请输入新的会话标题', oldTitle)?.trim()
    if (!title || title === oldTitle) return
    await updateConversationTitle(id, title)
    message.success('会话标题已更新')
    await loadConversations(convPage, conversationKeyword)
  }, [convPage, conversationKeyword, loadConversations])

  const lastQuestion = useMemo(() => [...messages].reverse().find((item) => item.role === 'user')?.content, [messages])

  if (!isLoggedIn()) return <Empty className="chat-login-empty" description="登录后可使用智能问答" />

  return (
    <div className="chat-page">
      <aside className="chat-sidebar">
        <div className="chat-sidebar-head">
          <div><span className="chat-eyebrow">CONVERSATIONS</span><h2>问答历史</h2></div>
          <Button type="primary" shape="circle" icon={<PlusOutlined />} onClick={handleNewChat} title="新建会话" />
        </div>
        <Input
          allowClear
          prefix={<SearchOutlined />}
          placeholder="搜索历史会话"
          value={conversationKeyword}
          onChange={(event) => setConversationKeyword(event.target.value)}
          onPressEnter={() => void loadConversations(1, conversationKeyword)}
          className="chat-history-search"
        />
        <div className="chat-conversation-list">
          {convLoading ? <Spin className="chat-list-spinner" /> : conversations.length ? conversations.map((conversation) => (
            <div key={conversation.id} className={`chat-conversation ${conversation.id === activeConversationId ? 'is-active' : ''}`}>
              <button onClick={() => { if (conversation.id !== activeConversationId) { stopStream(); setSending(false); void loadConversationDetail(conversation.id) } }}>
                <MessageOutlined />
                <span><strong>{conversation.title}</strong><small>{conversation.recordCount} 轮问答 · {conversation.updateTime}</small></span>
              </button>
              <Dropdown trigger={['click']} menu={{ items: [
                { key: 'rename', icon: <EditOutlined />, label: '重命名', onClick: () => void handleRename(conversation.id, conversation.title) },
                { key: 'delete', icon: <DeleteOutlined />, danger: true, label: '删除', onClick: () => void handleDeleteConversation(conversation.id) },
              ] }}><Button type="text" size="small" icon={<MoreOutlined />} /></Dropdown>
            </div>
          )) : <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无会话" />}
        </div>
        <div className="chat-sidebar-foot">共 {convTotal} 个会话</div>
      </aside>

      <main className="chat-main">
        <header className="chat-main-head">
          <div className="chat-assistant-mark">澜</div>
          <div><h1>澜知智能问答</h1><p><span className="online-dot" /> 基于校内知识库 · 回答可追溯</p></div>
          <Tag color="blue">{streamModel}</Tag>
        </header>

        <section className="chat-messages">
          {detailLoading ? <Spin className="chat-detail-spinner" /> : messages.length === 0 && !streamingText ? (
            <div className="chat-welcome">
              <div className="welcome-mark"><FileSearchOutlined /></div>
              <span className="chat-eyebrow">TRUSTED CAMPUS ANSWERS</span>
              <h2>你好，我是澜知</h2>
              <p>我会依据知识库中的河海校园资料回答，并标注可以核查的来源。</p>
              <div className="suggestion-grid">{SUGGESTIONS.map((item) => <button key={item} onClick={() => void handleSend(item)}>{item}<SendOutlined /></button>)}</div>
            </div>
          ) : (
            <>
              {messages.map((item, index) => <ChatMessage key={`${item.recordId || 'local'}-${index}`} item={item} onRetry={item.role === 'assistant' && index === messages.length - 1 && item.status !== 'COMPLETED' && lastQuestion ? () => void handleSend(lastQuestion) : undefined} />)}
              {(sending || streamingText) && <ChatMessage item={{ role: 'assistant', content: streamingText || '正在检索知识库…', sources: streamingSources, model: streamModel }} streaming />}
            </>
          )}
          {error && <div className="chat-error"><span>{error}</span>{lastQuestion && <Button type="link" icon={<ReloadOutlined />} onClick={() => void handleSend(lastQuestion)}>重新生成</Button>}</div>}
          <div ref={messagesEndRef} />
        </section>

        <footer className="chat-composer-wrap">
          <div className="chat-composer">
            <Input.TextArea
              value={draft}
              onChange={(event) => setDraft(event.target.value)}
              placeholder="输入校园问题，Enter 发送，Shift + Enter 换行"
              autoSize={{ minRows: 2, maxRows: 6 }}
              disabled={sending}
              onPressEnter={(event) => { if (!event.shiftKey) { event.preventDefault(); void handleSend(draft) } }}
            />
            {sending ? <Button danger icon={<StopOutlined />} onClick={handleStop}>停止</Button> : <Button type="primary" icon={<SendOutlined />} disabled={!draft.trim()} onClick={() => void handleSend(draft)}>发送</Button>}
          </div>
          <small>澜知仅依据已入库资料作答，重要信息请结合来源原文核验。</small>
        </footer>
      </main>
    </div>
  )
}

function ChatMessage({ item, streaming = false, onRetry }: { item: MessageItem; streaming?: boolean; onRetry?: () => void }) {
  const isUser = item.role === 'user'
  const copy = () => navigator.clipboard.writeText(item.content).then(() => message.success('已复制'))
  return (
    <article className={`chat-message ${isUser ? 'is-user' : 'is-assistant'}`}>
      <div className="message-avatar">{isUser ? '我' : '澜'}</div>
      <div className="message-column">
        <div className="message-meta"><strong>{isUser ? '你' : '澜知'}</strong>{!isUser && item.model && <span>{item.model}</span>}{item.latencyMs != null && <span>{(item.latencyMs / 1000).toFixed(1)}s</span>}</div>
        <div className={`message-bubble ${item.status === 'FAILED' ? 'is-failed' : ''}`}>
          <div className="message-content">{item.content}{streaming && <i className="typing-caret" />}</div>
          {!isUser && item.sources && item.sources.length > 0 && <SourceCards sources={item.sources} />}
        </div>
        {!streaming && <div className="message-actions"><Button type="text" size="small" icon={<CopyOutlined />} onClick={copy}>复制</Button>{onRetry && <Button type="text" size="small" icon={<ReloadOutlined />} onClick={onRetry}>重试</Button>}</div>}
      </div>
    </article>
  )
}

function SourceCards({ sources }: { sources: ChatSource[] }) {
  return (
    <details className="source-panel" open>
      <summary><FileSearchOutlined /> 参考来源 <span>{sources.length}</span></summary>
      <div className="source-list">{sources.map((source) => {
        const href = source.sourceUrl || `/api/doc/${source.docId}/preview`
        return <a key={`${source.docId}-${source.index}`} href={href} target="_blank" rel="noreferrer" className="source-card">
          <span className="source-index">{source.index}</span>
          <span><strong>{source.title || source.fileName}</strong><small>{source.fileName}{source.pageNumber ? ` · 第 ${source.pageNumber} 页` : ''}{source.chunkIndex != null ? ` · 片段 ${source.chunkIndex + 1}` : ''}</small><em>{source.content?.slice(0, 120)}{source.content?.length > 120 ? '…' : ''}</em></span>
          <Tag color="blue">{Math.round((source.score || 0) * 100)}%</Tag>
        </a>
      })}</div>
    </details>
  )
}
