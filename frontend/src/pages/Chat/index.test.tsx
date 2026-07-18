import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useAuthStore } from '../../store/auth'
import {
  deleteConversation,
  getConversationDetail,
  getConversations,
  sendChatStream,
  updateConversationTitle,
} from '../../api/chat'
import { ChatPage } from './index'

vi.mock('../../api/chat', () => ({
  deleteConversation: vi.fn(),
  getConversationDetail: vi.fn(),
  getConversations: vi.fn(),
  sendChatStream: vi.fn(),
  updateConversationTitle: vi.fn(),
}))

function streamResponse(frames: string[]): Response {
  const encoder = new TextEncoder()
  const stream = new ReadableStream({
    start(controller) {
      for (const frame of frames) controller.enqueue(encoder.encode(frame))
      controller.close()
    },
  })
  return new Response(stream, {
    status: 200,
    headers: { 'Content-Type': 'text/event-stream' },
  })
}

describe('ChatPage', () => {
  beforeEach(() => {
    useAuthStore.getState().login('test-token', {
      id: 1,
      username: 'admin',
      email: 'admin@example.test',
      role: 'admin',
      status: 1,
      createTime: '',
    })
    vi.mocked(getConversations).mockResolvedValue({
      records: [],
      total: 0,
      size: 20,
      current: 1,
    })
    vi.mocked(getConversationDetail).mockRejectedValue(new Error('unused'))
    vi.mocked(deleteConversation).mockResolvedValue()
    vi.mocked(updateConversationTitle).mockResolvedValue()
    Object.defineProperty(HTMLElement.prototype, 'scrollIntoView', {
      configurable: true,
      value: vi.fn(() => Promise.resolve()),
    })
    Object.defineProperty(globalThis, 'ResizeObserver', {
      configurable: true,
      value: class ResizeObserver {
        observe() {}
        unobserve() {}
        disconnect() {}
      },
    })
  })

  it('keeps rendering while stream updates trigger auto-scroll effects', async () => {
    vi.mocked(sendChatStream).mockResolvedValue(streamResponse([
      'event:meta\ndata:{"conversationId":8,"recordId":9,"model":"qwen-plus","sources":[]}\n\n',
      'event:token\ndata:{"text":"流式回答"}\n\n',
      'event:done\ndata:{"recordId":9}\n\n',
    ]))

    render(<ChatPage />)
    const input = await screen.findByPlaceholderText('输入校园问题，Enter 发送，Shift + Enter 换行')
    fireEvent.change(input, { target: { value: '测试问题' } })
    fireEvent.click(screen.getByRole('button', { name: 'send 发送' }))

    expect(await screen.findByText('流式回答')).toBeInTheDocument()
    await waitFor(() => expect(sendChatStream).toHaveBeenCalledOnce())
    expect(screen.getByText('澜知智能问答')).toBeInTheDocument()
  })
})
