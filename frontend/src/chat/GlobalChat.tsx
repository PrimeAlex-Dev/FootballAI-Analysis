import { useEffect, useRef, useState } from 'react'
import { MessageCircle, Send, X } from 'lucide-react'
import { ApiError, errorMessage, request } from '../shared/api'
import './global-chat.css'

type ChatMessage = {
  id: number
  userId: number
  username: string
  role: 'ADMIN' | 'EXPERT' | 'CUSTOMER'
  clientMessageId: string
  content: string
  createdAt: string
}
type ChatHistory = { messages: ChatMessage[]; hasMore: boolean }
type SocketEvent = {
  type?: string
  code?: string
  retryAfterSeconds?: number
  message?: ChatMessage
}

function mergeMessages(current: ChatMessage[], incoming: ChatMessage[]) {
  const byId = new Map(current.map((message) => [message.id, message]))
  incoming.forEach((message) => byId.set(message.id, message))
  return Array.from(byId.values()).sort((left, right) => left.id - right.id)
}

function createMessageId() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 0x0f) | 0x40
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  const hex = Array.from(bytes, (byte) =>
    byte.toString(16).padStart(2, '0'),
  ).join('')
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`
}

function waitLabel(seconds: number) {
  if (seconds < 60) return `${seconds} giây`
  if (seconds < 3600) return `${Math.ceil(seconds / 60)} phút`
  return `${Math.ceil(seconds / 3600)} giờ`
}

function limitMessage(event: { code?: string; retryAfterSeconds?: number }) {
  const wait = waitLabel(Math.max(1, event.retryAfterSeconds ?? 1))
  switch (event.code) {
    case 'TOO_FAST':
      return `Bạn gửi quá nhanh. Thử lại sau ${wait}.`
    case 'HOURLY_LIMIT':
      return `Bạn đã gửi đủ 30 tin trong 60 phút. Thử lại sau ${wait}.`
    case 'DAILY_LIMIT':
      return `Bạn đã gửi đủ 100 tin trong 24 giờ. Thử lại sau ${wait}.`
    case 'ROOM_BUSY':
      return `Chat đang có quá nhiều tin. Thử lại sau ${wait}.`
    case 'TOO_MANY_CONNECTIONS':
      return 'Tài khoản đang mở chat ở quá nhiều tab.'
    default:
      return 'Không gửi được tin nhắn. Vui lòng kiểm tra nội dung và thử lại.'
  }
}

const chatTime = new Intl.DateTimeFormat('vi-VN', {
  timeZone: 'Asia/Ho_Chi_Minh',
  hour: '2-digit',
  minute: '2-digit',
  day: '2-digit',
  month: '2-digit',
})

const roleLabels: Record<ChatMessage['role'], string> = {
  ADMIN: 'Admin',
  EXPERT: 'Chuyên gia',
  CUSTOMER: 'Khách',
}

export default function GlobalChat({ userId }: { userId: number }) {
  const [open, setOpen] = useState(false)
  const [connected, setConnected] = useState(false)
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [hasMore, setHasMore] = useState(false)
  const [loading, setLoading] = useState(false)
  const [loadingOlder, setLoadingOlder] = useState(false)
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)
  const [notice, setNotice] = useState('')
  const [newCount, setNewCount] = useState(0)
  const socket = useRef<WebSocket | null>(null)
  const list = useRef<HTMLDivElement | null>(null)
  const reconnect = useRef(0)

  useEffect(() => {
    if (!open) return
    let active = true
    let timer: number | undefined
    let heartbeat: number | undefined
    const controller = new AbortController()

    function append(incoming: ChatMessage[], countNew = false) {
      const view = list.current
      const nearBottom =
        !view || view.scrollHeight - view.scrollTop - view.clientHeight < 100
      setMessages((current) => mergeMessages(current, incoming))
      if (nearBottom) {
        setNewCount(0)
        window.requestAnimationFrame(() => {
          if (list.current) list.current.scrollTop = list.current.scrollHeight
        })
      } else if (countNew) {
        setNewCount((current) => current + incoming.length)
      }
    }

    async function loadLatest() {
      setLoading(true)
      try {
        const page = await request<ChatHistory>('/chat/messages?size=30', {
          signal: controller.signal,
        })
        if (!active) return
        append(page.messages)
        setHasMore(page.hasMore)
      } catch {
        if (active) setNotice('Không tải được lịch sử chat. Vui lòng thử lại.')
      } finally {
        if (active) setLoading(false)
      }
    }

    function connect() {
      if (!active) return
      const token = sessionStorage.getItem('football-auth-token')
      if (!token) {
        setNotice('Vui lòng đăng nhập lại để sử dụng chat.')
        return
      }
      const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
      const connection = new WebSocket(
        `${protocol}//${window.location.host}/api/chat/ws`,
      )
      let fatalError = ''
      socket.current = connection
      connection.onopen = () => {
        if (active) {
          connection.send(JSON.stringify({ type: 'AUTH', token }))
          heartbeat = window.setInterval(() => {
            if (connection.readyState === WebSocket.OPEN)
              connection.send(JSON.stringify({ type: 'PING' }))
          }, 45_000)
        }
      }
      connection.onmessage = (messageEvent) => {
        if (!active) return
        let event: SocketEvent
        try {
          event = JSON.parse(messageEvent.data) as SocketEvent
        } catch {
          return
        }
        if (event.type === 'AUTH_OK') {
          setConnected(true)
          reconnect.current = 0
          setNotice('')
          void loadLatest()
        } else if (
          (event.type === 'MESSAGE' || event.type === 'SENT') &&
          event.message
        ) {
          append([event.message], event.type === 'MESSAGE')
        } else if (event.type === 'ERROR') {
          fatalError =
            event.code === 'TOO_MANY_CONNECTIONS' ? limitMessage(event) : ''
          setNotice(limitMessage(event))
        }
      }
      connection.onclose = () => {
        if (!active) return
        window.clearInterval(heartbeat)
        setConnected(false)
        if (fatalError) {
          setNotice(fatalError)
          return
        }
        setNotice('Mất kết nối realtime. Đang kết nối lại...')
        const delay = Math.min(30_000, 1_000 * 2 ** reconnect.current)
        reconnect.current = Math.min(reconnect.current + 1, 5)
        timer = window.setTimeout(connect, delay)
      }
      connection.onerror = () => connection.close()
    }

    void loadLatest()
    const expiryCheck = window.setInterval(() => {
      const cutoff = Date.now() - 24 * 60 * 60 * 1000
      setMessages((current) =>
        current.filter((message) => Date.parse(message.createdAt) > cutoff),
      )
    }, 60_000)
    connect()
    return () => {
      active = false
      controller.abort()
      window.clearTimeout(timer)
      window.clearInterval(heartbeat)
      window.clearInterval(expiryCheck)
      socket.current?.close()
      socket.current = null
      setConnected(false)
      setSending(false)
      reconnect.current = 0
    }
  }, [userId, open])

  async function loadOlder() {
    if (loadingOlder || !hasMore || messages.length === 0) return
    const beforeId = messages[0].id
    const oldHeight = list.current?.scrollHeight ?? 0
    setLoadingOlder(true)
    try {
      const page = await request<ChatHistory>(
        `/chat/messages?beforeId=${beforeId}&size=30`,
      )
      setMessages((current) => mergeMessages(current, page.messages))
      setHasMore(page.hasMore)
      window.requestAnimationFrame(() => {
        if (list.current)
          list.current.scrollTop += list.current.scrollHeight - oldHeight
      })
    } catch {
      setNotice('Không tải được tin cũ. Vui lòng thử lại.')
    } finally {
      setLoadingOlder(false)
    }
  }

  async function send(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const content = draft.trim()
    if (!content || sending) return
    if (Array.from(content).length > 500) {
      setNotice('Tin nhắn không được vượt quá 500 ký tự.')
      return
    }
    let clientMessageId: string
    try {
      clientMessageId = createMessageId()
    } catch {
      setNotice('Không thể chuẩn bị tin nhắn. Vui lòng thử lại.')
      return
    }
    setNotice('')
    setSending(true)
    try {
      const message = await request<ChatMessage>('/chat/messages', {
        method: 'POST',
        body: JSON.stringify({ clientMessageId, content }),
      })
      setMessages((current) => mergeMessages(current, [message]))
      setDraft((current) => (current.trim() === content ? '' : current))
      setNotice('')
      window.requestAnimationFrame(() => {
        if (list.current) list.current.scrollTop = list.current.scrollHeight
      })
    } catch (error) {
      setNotice(
        error instanceof ApiError && error.code
          ? limitMessage(error)
          : errorMessage(error),
      )
    } finally {
      setSending(false)
    }
  }

  return (
    <div className="global-chat-widget">
      <button
        type="button"
        className="global-chat-toggle"
        aria-label={open ? 'Đóng chat chung' : 'Mở chat chung'}
        aria-expanded={open}
        onClick={() => setOpen((current) => !current)}
      >
        {open ? <X size={23} /> : <MessageCircle size={23} />}
        <span>{open ? 'Đóng' : 'Chat chung'}</span>
      </button>
      {open && (
        <section className="global-chat-panel" aria-label="Chat chung">
          <header className="global-chat-header">
            <div>
              <h1>Chat chung</h1>
              <span>{connected ? 'Đang kết nối' : 'Ngoại tuyến'}</span>
            </div>
            <button
              type="button"
              className="global-chat-close"
              onClick={() => setOpen(false)}
              aria-label="Đóng chat"
            >
              <X size={18} />
            </button>
          </header>
          <div
            className="global-chat-list"
            ref={list}
            role="log"
            aria-live="polite"
          >
            {hasMore && (
              <button
                type="button"
                className="global-chat-older"
                disabled={loadingOlder}
                onClick={() => void loadOlder()}
              >
                {loadingOlder ? 'Đang tải...' : 'Xem tin cũ hơn'}
              </button>
            )}
            {loading && messages.length === 0 && <p>Đang tải tin nhắn...</p>}
            {!loading && messages.length === 0 && (
              <p>Chưa có tin nhắn trong 24 giờ qua.</p>
            )}
            {messages.map((message) => (
              <article
                key={message.id}
                className={`global-chat-message role-${message.role.toLowerCase()}${message.userId === userId ? ' mine' : ''}`}
              >
                <div>
                  <span className="global-chat-author">
                    <strong>{message.username}</strong>
                    <span className="global-chat-role">
                      {roleLabels[message.role]}
                    </span>
                  </span>
                  <time dateTime={message.createdAt}>
                    {chatTime.format(new Date(message.createdAt))}
                  </time>
                </div>
                <p>{message.content}</p>
              </article>
            ))}
          </div>
          {newCount > 0 && (
            <button
              type="button"
              className="global-chat-new"
              onClick={() => {
                if (list.current)
                  list.current.scrollTop = list.current.scrollHeight
                setNewCount(0)
              }}
            >
              {newCount} tin mới · Xem tin mới nhất
            </button>
          )}
          <form className="global-chat-compose" onSubmit={send}>
            {notice && (
              <p role="alert" className="global-chat-notice">
                {notice}
              </p>
            )}
            <div>
              <input
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                maxLength={500}
                disabled={sending}
                placeholder="Nhắn tin cho mọi người..."
                aria-label="Nội dung tin nhắn"
              />
              <button
                type="submit"
                aria-label="Gửi tin nhắn"
                disabled={sending || !draft.trim()}
              >
                <Send size={19} />
              </button>
            </div>
            <small>
              {Array.from(draft).length}/500 · Tin nhắn tồn tại 24 giờ
            </small>
          </form>
        </section>
      )}
    </div>
  )
}
