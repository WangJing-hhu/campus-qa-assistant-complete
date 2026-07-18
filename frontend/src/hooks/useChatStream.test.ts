import { act, renderHook } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { useChatStream } from './useChatStream'

function streamResponse(frames: string[]): Response {
  const encoder = new TextEncoder()
  let index = 0
  return {
    ok: true,
    body: {
      getReader: () => ({
        read: async () => index < frames.length
          ? { done: false, value: encoder.encode(frames[index++]) }
          : { done: true, value: undefined },
        cancel: vi.fn(),
      }),
    },
  } as unknown as Response
}

describe('useChatStream', () => {
  it('parses meta, token and done events across network chunks', async () => {
    const onMeta = vi.fn()
    const onToken = vi.fn()
    const onDone = vi.fn()
    const onError = vi.fn()
    const { result } = renderHook(() => useChatStream())
    const response = streamResponse([
      'event: meta\ndata: {"conversationId":7,"recordId":9,"sources":[]}\n\n',
      'event: token\ndata: {"text":"澜"}\n',
      '\nevent: token\ndata: {"text":"知"}\n\nevent: done\ndata: {"recordId":9}\n\n',
    ])

    await act(async () => {
      await result.current.startStream(async () => response, {
        onMeta, onToken, onDone, onError,
      })
    })

    expect(onMeta).toHaveBeenCalledWith(expect.objectContaining({ conversationId: 7 }))
    expect(onToken.mock.calls.flat()).toEqual(['澜', '知'])
    expect(onDone).toHaveBeenCalledWith(9)
    expect(onError).not.toHaveBeenCalled()
  })

  it('reports an interrupted stream without a done or error event', async () => {
    const onError = vi.fn()
    const { result } = renderHook(() => useChatStream())

    await act(async () => {
      await result.current.startStream(
        async () => streamResponse(['event: token\ndata: {"text":"partial"}\n\n']),
        { onError },
      )
    })

    expect(onError).toHaveBeenCalledWith('连接中断')
  })
})
