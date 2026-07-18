import { useEffect, useState } from 'react'
import { Button, Empty, Skeleton, Tag } from 'antd'
import { CheckCircleOutlined, ClockCircleOutlined, FileTextOutlined, MessageOutlined, WarningOutlined } from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import { getDocumentList } from '../../api/document'
import { getConversations } from '../../api/chat'
import type { Conversation } from '../../types/chat'
import type { DocumentItem } from '../../types/document'
import '../../styles/dashboard.css'

type DashboardState = {
  total: number; completed: number; failed: number
  documents: DocumentItem[]; conversations: Conversation[]; backendUp: boolean
}

export function Dashboard() {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [state, setState] = useState<DashboardState>({ total: 0, completed: 0, failed: 0, documents: [], conversations: [], backendUp: false })

  useEffect(() => {
    Promise.all([
      getDocumentList({ page: 1, size: 5 }),
      getDocumentList({ page: 1, size: 1, status: 'COMPLETED' }),
      getDocumentList({ page: 1, size: 1, status: 'FAILED' }),
      getConversations({ page: 1, size: 5 }),
      fetch('/api/health').then((response) => response.ok).catch(() => false),
    ]).then(([all, completed, failed, conversations, backendUp]) => {
      setState({ total: all.total, completed: completed.total, failed: failed.total, documents: all.records || [], conversations: conversations.records || [], backendUp })
    }).finally(() => setLoading(false))
  }, [])

  if (loading) return <div className="dashboard-page"><Skeleton active paragraph={{ rows: 10 }} /></div>

  return (
    <div className="dashboard-page">
      <section className="dashboard-hero">
        <div><span className="eyebrow">LANZHI CAMPUS KNOWLEDGE</span><h1>让校园知识有据可循</h1><p>集中管理河海校园资料，用可追溯的 RAG 问答快速找到可信答案。</p></div>
        <div className="dashboard-actions"><Button type="primary" icon={<MessageOutlined />} onClick={() => navigate('/chat')}>开始问答</Button><Button icon={<FileTextOutlined />} onClick={() => navigate('/admin/knowledge')}>管理知识库</Button></div>
      </section>
      <section className="metric-grid">
        <Metric icon={<FileTextOutlined />} label="知识文档" value={state.total} tone="blue" />
        <Metric icon={<CheckCircleOutlined />} label="处理完成" value={state.completed} tone="green" />
        <Metric icon={<WarningOutlined />} label="待处理异常" value={state.failed} tone="orange" />
        <Metric icon={<MessageOutlined />} label="最近会话" value={state.conversations.length} tone="violet" />
      </section>
      <section className="dashboard-grid">
        <div className="dashboard-panel"><header><div><span>RECENT FILES</span><h2>最近文档</h2></div><Button type="link" onClick={() => navigate('/admin/knowledge')}>查看全部</Button></header>{state.documents.length ? state.documents.map((doc) => <div className="recent-row" key={doc.id}><span className={`file-badge file-${doc.fileType.toLowerCase()}`}>{doc.fileType.toUpperCase()}</span><div><strong>{doc.title}</strong><small>{doc.chunkCount || 0} 个知识片段 · {doc.createTime}</small></div><Tag color={doc.status === 'COMPLETED' ? 'success' : doc.status === 'FAILED' ? 'error' : 'processing'}>{doc.status === 'COMPLETED' ? '已完成' : doc.status === 'FAILED' ? '失败' : '处理中'}</Tag></div>) : <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无文档" />}</div>
        <div className="dashboard-panel"><header><div><span>RECENT CHATS</span><h2>最近会话</h2></div><Button type="link" onClick={() => navigate('/chat')}>进入问答</Button></header>{state.conversations.length ? state.conversations.map((conversation) => <button className="conversation-row" key={conversation.id} onClick={() => navigate('/chat')}><MessageOutlined /><span><strong>{conversation.title}</strong><small>{conversation.recordCount} 轮问答 · {conversation.updateTime}</small></span></button>) : <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无会话" />}</div>
      </section>
      <section className="service-strip"><span className={`service-dot ${state.backendUp ? 'is-up' : ''}`} /><div><strong>平台服务</strong><small>{state.backendUp ? 'Java 后端已连接，知识库与问答服务可用' : '服务连接异常，请检查 Docker 容器状态'}</small></div><Tag icon={state.backendUp ? <CheckCircleOutlined /> : <ClockCircleOutlined />} color={state.backendUp ? 'success' : 'error'}>{state.backendUp ? '在线' : '异常'}</Tag></section>
    </div>
  )
}

function Metric({ icon, label, value, tone }: { icon: React.ReactNode; label: string; value: number; tone: string }) {
  return <div className={`metric-card metric-${tone}`}><span className="metric-icon">{icon}</span><div><small>{label}</small><strong>{value}</strong></div></div>
}
