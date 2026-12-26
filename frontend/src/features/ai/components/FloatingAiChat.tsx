import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  AlertTriangle,
  Bot,
  Check,
  Clock,
  Copy,
  ExternalLink,
  History,
  Maximize2,
  MessageSquarePlus,
  Minimize2,
  PackageSearch,
  Send,
  ShieldAlert,
  Sparkles,
  TrendingUp,
  Warehouse,
  X,
} from 'lucide-react'
import { toast } from 'sonner'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'
import {
  askAiAssistantApi,
  getConversationMessagesApi,
  listConversationsApi,
  type AssistantAction,
  type AssistantTableBlock,
} from '../api/ai.api'

interface ChatBubble {
  id: string
  role: 'USER' | 'ASSISTANT'
  content: string
  usedScopes?: string[]
  deniedScopes?: string[]
  suggestions?: string[]
  dataTables?: AssistantTableBlock[]
  proposedActions?: AssistantAction[]
  llmUsed?: boolean | null
  llmProvider?: string | null
  createdAt: string
}

interface QuickPromptCard {
  label: string
  prompt: string
  tone: string
  icon: 'alert' | 'clock' | 'trend' | 'search'
}

function getContextPromptCards(pathname: string): QuickPromptCard[] {
  if (pathname.startsWith('/inventory') || pathname.startsWith('/stocktakes')) {
    return [
      {
        label: 'Hàng tồn thấp',
        prompt: 'Sản phẩm nào đang tồn thấp dưới mức tối thiểu?',
        tone: 'text-amber-600 bg-amber-500/10 border-amber-500/20 hover:border-amber-500/40',
        icon: 'alert',
      },
      {
        label: 'Sắp hết hạn FEFO',
        prompt: 'Có lô hàng nào sắp hết hạn cần ưu tiên xuất FEFO không?',
        tone: 'text-rose-600 bg-rose-500/10 border-rose-500/20 hover:border-rose-500/40',
        icon: 'clock',
      },
      {
        label: 'Tồn kho bán chậm',
        prompt: 'Liệt kê các sản phẩm bán chậm tồn kho cao.',
        tone: 'text-indigo-600 bg-indigo-500/10 border-indigo-500/20 hover:border-indigo-500/40',
        icon: 'search',
      },
      {
        label: 'Gợi ý nhập thêm',
        prompt: 'Sản phẩm nào cần đặt mua bổ sung tuần này?',
        tone: 'text-emerald-600 bg-emerald-500/10 border-emerald-500/20 hover:border-emerald-500/40',
        icon: 'trend',
      },
    ]
  }
  if (pathname.startsWith('/purchases') || pathname.startsWith('/receipts')) {
    return [
      {
        label: 'PO chờ duyệt',
        prompt: 'Đơn mua hàng nào đang chờ phê duyệt?',
        tone: 'text-blue-600 bg-blue-500/10 border-blue-500/20 hover:border-blue-500/40',
        icon: 'clock',
      },
      {
        label: 'Gợi ý đặt hàng',
        prompt: 'Gợi ý những sản phẩm cần đặt mua bổ sung tuần này?',
        tone: 'text-emerald-600 bg-emerald-500/10 border-emerald-500/20 hover:border-emerald-500/40',
        icon: 'trend',
      },
      {
        label: 'Cảnh báo thiếu hàng',
        prompt: 'Sản phẩm nào đang hết hàng hoặc tồn thấp khẩn cấp?',
        tone: 'text-amber-600 bg-amber-500/10 border-amber-500/20 hover:border-amber-500/40',
        icon: 'alert',
      },
      {
        label: 'Tổng quan nhập kho',
        prompt: 'Tổng quan tình hình đơn mua và nhập kho gần đây?',
        tone: 'text-indigo-600 bg-indigo-500/10 border-indigo-500/20 hover:border-indigo-500/40',
        icon: 'search',
      },
    ]
  }
  if (pathname.startsWith('/sales') || pathname.startsWith('/issues')) {
    return [
      {
        label: 'Top bán chạy',
        prompt: 'Sản phẩm nào đang bán chạy nhất 30 ngày qua?',
        tone: 'text-emerald-600 bg-emerald-500/10 border-emerald-500/20 hover:border-emerald-500/40',
        icon: 'trend',
      },
      {
        label: 'Đơn bán chờ duyệt',
        prompt: 'Đơn bán hàng nào đang chờ duyệt hoặc chờ xuất kho?',
        tone: 'text-blue-600 bg-blue-500/10 border-blue-500/20 hover:border-blue-500/40',
        icon: 'clock',
      },
      {
        label: 'Kiểm tra khả dụng',
        prompt: 'Kiểm tra tồn khả dụng các mã hàng chủ lực hiện tại.',
        tone: 'text-indigo-600 bg-indigo-500/10 border-indigo-500/20 hover:border-indigo-500/40',
        icon: 'search',
      },
      {
        label: 'Cảnh báo thiếu tồn',
        prompt: 'Mã hàng nào có nguy cơ thiếu hàng không đủ xuất?',
        tone: 'text-amber-600 bg-amber-500/10 border-amber-500/20 hover:border-amber-500/40',
        icon: 'alert',
      },
    ]
  }
  return [
    {
      label: 'Tồn thấp & hết hàng',
      prompt: 'Tình hình tồn kho hiện tại và các mã sắp hết hàng?',
      tone: 'text-amber-600 bg-amber-500/10 border-amber-500/20 hover:border-amber-500/40',
      icon: 'alert',
    },
    {
      label: 'Gợi ý nhập hàng AI',
      prompt: 'Sản phẩm nào cần ưu tiên nhập thêm tuần này?',
      tone: 'text-emerald-600 bg-emerald-500/10 border-emerald-500/20 hover:border-emerald-500/40',
      icon: 'trend',
    },
    {
      label: 'Đơn chờ phê duyệt',
      prompt: 'Đơn mua và đơn bán nào đang chờ phê duyệt?',
      tone: 'text-blue-600 bg-blue-500/10 border-blue-500/20 hover:border-blue-500/40',
      icon: 'clock',
    },
    {
      label: 'Cảnh báo bất thường',
      prompt: 'Tóm tắt các cảnh báo tồn kho nghiêm trọng đang mở?',
      tone: 'text-rose-600 bg-rose-500/10 border-rose-500/20 hover:border-rose-500/40',
      icon: 'search',
    },
  ]
}

function PromptIcon({ type }: { type: QuickPromptCard['icon'] }) {
  switch (type) {
    case 'alert':
      return <AlertTriangle className="size-3.5 shrink-0" />
    case 'clock':
      return <Clock className="size-3.5 shrink-0" />
    case 'trend':
      return <TrendingUp className="size-3.5 shrink-0" />
    default:
      return <PackageSearch className="size-3.5 shrink-0" />
  }
}

/** Lightweight inline formatter for **bold** and `code` tokens in AI responses */
function renderFormattedLine(line: string, keyPrefix: string): ReactNode[] {
  const tokens = line.split(/(\*\*[^*]+\*\*|`[^`]+`)/g)
  return tokens.map((tok, idx) => {
    if (tok.startsWith('**') && tok.endsWith('**') && tok.length > 4) {
      return (
        <strong key={`${keyPrefix}-${idx}`} className="font-semibold text-foreground">
          {tok.slice(2, -2)}
        </strong>
      )
    }
    if (tok.startsWith('`') && tok.endsWith('`') && tok.length > 2) {
      return (
        <code
          key={`${keyPrefix}-${idx}`}
          className="rounded bg-primary/10 px-1 py-0.5 font-mono text-[11px] font-medium text-primary"
        >
          {tok.slice(1, -1)}
        </code>
      )
    }
    return <span key={`${keyPrefix}-${idx}`}>{tok}</span>
  })
}

function FormattedMessage({ content }: { content: string }) {
  const lines = content.split('\n')
  return (
    <div className="space-y-1">
      {lines.map((raw, idx) => {
        const trimmed = raw.trim()
        if (!trimmed) return <div key={idx} className="h-1" />
        if (trimmed.startsWith('- ') || trimmed.startsWith('• ') || trimmed.startsWith('* ')) {
          return (
            <div key={idx} className="flex items-start gap-1.5 pl-0.5">
              <span className="mt-1.5 size-1.5 shrink-0 rounded-full bg-primary/70" />
              <span className="flex-1">{renderFormattedLine(trimmed.slice(2), `b-${idx}`)}</span>
            </div>
          )
        }
        return <p key={idx}>{renderFormattedLine(raw, `p-${idx}`)}</p>
      })}
    </div>
  )
}

function formatShortTime(iso: string): string {
  try {
    return new Date(iso).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })
  } catch {
    return ''
  }
}

export function FloatingAiChat() {
  const user = useAuthStore((s) => s.user)
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canAsk = hasPermission(PERMISSIONS.AI_ASSISTANT_ASK)
  const canReadWarehouses = hasPermission(PERMISSIONS.WAREHOUSE_READ)

  const location = useLocation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const [open, setOpen] = useState(false)
  const [expanded, setExpanded] = useState(false)
  const [showHistory, setShowHistory] = useState(false)
  const [question, setQuestion] = useState('')
  const [warehouseId, setWarehouseId] = useState('')
  const [conversationId, setConversationId] = useState<number | undefined>(undefined)
  const [messages, setMessages] = useState<ChatBubble[]>([])
  const [copiedId, setCopiedId] = useState<string | null>(null)
  const [loadingConvId, setLoadingConvId] = useState<number | null>(null)

  const scrollRef = useRef<HTMLDivElement | null>(null)

  const warehousesQuery = useQuery({
    queryKey: ['ai', 'floating-warehouses'],
    queryFn: () => listWarehousesApi({ status: 'ACTIVE', page: 0, size: 50 }),
    enabled: open && canAsk && canReadWarehouses,
    staleTime: 60_000,
  })

  const conversationsQuery = useQuery({
    queryKey: ['ai', 'conversations', 'floating'],
    queryFn: () => listConversationsApi({ page: 0, size: 8 }),
    enabled: open && showHistory && canAsk,
    staleTime: 15_000,
  })

  const promptCards = useMemo(
    () => getContextPromptCards(location.pathname),
    [location.pathname],
  )

  useEffect(() => {
    if (open && scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight
    }
  }, [messages, open, expanded])

  const askMutation = useMutation({
    mutationFn: (q: string) =>
      askAiAssistantApi({
        question: q,
        warehouseId: warehouseId ? Number(warehouseId) : undefined,
        conversationId,
      }),
    onSuccess: (res) => {
      if (res.conversation_id) {
        setConversationId(res.conversation_id)
      }
      setMessages((prev) => [
        ...prev,
        {
          id: `ai-${Date.now()}`,
          role: 'ASSISTANT',
          content: res.answer,
          usedScopes: res.used_scopes,
          deniedScopes: res.denied_scopes,
          suggestions: res.suggestions,
          dataTables: res.data_tables,
          proposedActions: res.proposed_actions,
          llmUsed: res.llm_used,
          llmProvider: res.llm_provider,
          createdAt: res.generated_at,
        },
      ])
      queryClient.invalidateQueries({ queryKey: ['ai', 'conversations'] })
    },
    onError: (err) => {
      const apiErr = normalizeApiError(err)
      toast.error(apiErr.message || 'Không thể kết nối Trợ lý AI')
      setMessages((prev) => [
        ...prev,
        {
          id: `err-${Date.now()}`,
          role: 'ASSISTANT',
          content: `Không thể xử lý câu hỏi lúc này: ${apiErr.message}`,
          createdAt: new Date().toISOString(),
        },
      ])
    },
  })

  if (!canAsk) {
    return null
  }

  const handleSend = (overrideQuestion?: string) => {
    const trimmed = (overrideQuestion ?? question).trim()
    if (!trimmed || askMutation.isPending) return

    setShowHistory(false)
    setMessages((prev) => [
      ...prev,
      {
        id: `user-${Date.now()}`,
        role: 'USER',
        content: trimmed,
        createdAt: new Date().toISOString(),
      },
    ])
    setQuestion('')
    askMutation.mutate(trimmed)
  }

  const handleNewChat = () => {
    setConversationId(undefined)
    setMessages([])
    setQuestion('')
    setShowHistory(false)
  }

  const handleSelectConversation = async (id: number) => {
    setLoadingConvId(id)
    try {
      const items = await getConversationMessagesApi(id)
      setConversationId(id)
      setMessages(
        items.map((m) => ({
          id: `hist-${m.id}`,
          role: m.role,
          content: m.content,
          usedScopes: m.usedScopes,
          deniedScopes: m.deniedScopes,
          suggestions: m.suggestions,
          dataTables: m.dataTables,
          proposedActions: m.proposedActions,
          llmUsed: m.llmUsed,
          llmProvider: m.llmProvider,
          createdAt: m.createdAt,
        })),
      )
      setShowHistory(false)
    } catch (err) {
      toast.error(normalizeApiError(err).message || 'Không tải được lịch sử hội thoại')
    } finally {
      setLoadingConvId(null)
    }
  }

  const handleCopy = async (id: string, text: string) => {
    try {
      await navigator.clipboard.writeText(text)
      setCopiedId(id)
      setTimeout(() => setCopiedId((curr) => (curr === id ? null : curr)), 1800)
    } catch {
      toast.error('Không thể sao chép nội dung')
    }
  }

  const greetingName = user?.fullName?.trim().split(' ').slice(-1)[0] || user?.username || 'bạn'

  return (
    <div className="fixed right-5 bottom-5 z-50 flex flex-col items-end gap-3">
      {open && (
        <div
          role="dialog"
          aria-label="Hộp thoại Trợ lý AI ISCMS"
          className={`flex flex-col overflow-hidden rounded-3xl border border-border/70 bg-card/95 backdrop-blur-xl shadow-[0_20px_60px_-15px_rgba(37,99,235,0.28)] ring-1 ring-black/5 transition-all duration-200 ${expanded
              ? 'h-[660px] max-h-[86vh] w-[calc(100vw-2.5rem)] max-w-[580px]'
              : 'h-[580px] max-h-[82vh] w-[calc(100vw-2.5rem)] max-w-[430px]'
            }`}
        >
          {/* Modern Gradient Header */}
          <div className="relative bg-gradient-to-r from-blue-600 via-indigo-600 to-violet-600 px-4 py-3.5 text-white">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-3 min-w-0">
                <div className="relative flex size-10 shrink-0 items-center justify-center rounded-2xl bg-white/18 shadow-inner ring-1 ring-white/25">
                  <Sparkles className="size-5 text-white" />
                  <span className="absolute -right-0.5 -bottom-0.5 size-2.5 rounded-full bg-emerald-400 ring-2 ring-indigo-600" />
                </div>
                <div className="min-w-0">
                  <div className="flex items-center gap-1.5">
                    <p className="truncate text-sm font-semibold tracking-tight">
                      Trợ lý AI ISCMS
                    </p>
                    <span className="rounded-full bg-white/20 px-1.5 py-0.5 text-[10px] font-medium">
                      Copilot
                    </span>
                  </div>
                  <p className="truncate text-[11px] text-white/80">
                    Phân tích kho thông minh · Tuân thủ RBAC
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  title="Lịch sử hội thoại gần đây"
                  onClick={() => setShowHistory((v) => !v)}
                  className={`flex size-8 items-center justify-center rounded-xl transition-colors ${showHistory ? 'bg-white text-indigo-600' : 'bg-white/15 text-white hover:bg-white/25'
                    }`}
                >
                  <History className="size-4" />
                </button>
                <button
                  type="button"
                  title="Cuộc trò chuyện mới"
                  onClick={handleNewChat}
                  className="flex size-8 items-center justify-center rounded-xl bg-white/15 text-white transition-colors hover:bg-white/25"
                >
                  <MessageSquarePlus className="size-4" />
                </button>
                <button
                  type="button"
                  title={expanded ? 'Thu gọn hộp chat' : 'Mở rộng hộp chat'}
                  onClick={() => setExpanded((v) => !v)}
                  className="hidden sm:flex size-8 items-center justify-center rounded-xl bg-white/15 text-white transition-colors hover:bg-white/25"
                >
                  {expanded ? <Minimize2 className="size-4" /> : <Maximize2 className="size-4" />}
                </button>
                <button
                  type="button"
                  title="Mở trang AI Analytics toàn màn hình"
                  onClick={() => {
                    setOpen(false)
                    navigate('/ai')
                  }}
                  className="flex size-8 items-center justify-center rounded-xl bg-white/15 text-white transition-colors hover:bg-white/25"
                >
                  <ExternalLink className="size-3.5" />
                </button>
                <button
                  type="button"
                  title="Đóng hộp thoại"
                  onClick={() => setOpen(false)}
                  className="flex size-8 items-center justify-center rounded-xl bg-white/15 text-white transition-colors hover:bg-white/25"
                >
                  <X className="size-4" />
                </button>
              </div>
            </div>

            {/* Compact Warehouse Scope Selector */}
            {canReadWarehouses && (warehousesQuery.data?.items.length ?? 0) > 0 && (
              <div className="mt-2.5 flex items-center gap-2 rounded-xl bg-white/12 px-2.5 py-1.5 text-[11px] ring-1 ring-white/15">
                <Warehouse className="size-3.5 shrink-0 text-white/85" />
                <span className="shrink-0 text-white/80">Kho:</span>
                <select
                  value={warehouseId}
                  onChange={(e) => setWarehouseId(e.target.value)}
                  className="w-full bg-transparent text-xs font-medium text-white outline-none [&>option]:bg-card [&>option]:text-foreground"
                >
                  <option value="">Tất cả kho trong phạm vi</option>
                  {(warehousesQuery.data?.items ?? []).map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.code} — {w.name}
                    </option>
                  ))}
                </select>
              </div>
            )}
          </div>

          {/* Collapsible Recent Conversations Panel */}
          {showHistory && (
            <div className="max-h-48 overflow-y-auto border-b border-border bg-muted/40 px-3.5 py-2.5">
              <div className="mb-1.5 flex items-center justify-between text-[11px] font-semibold uppercase tracking-wide text-muted-foreground">
                <span>Hội thoại gần đây</span>
                <button
                  type="button"
                  onClick={() => setShowHistory(false)}
                  className="text-primary hover:underline"
                >
                  Đóng
                </button>
              </div>
              {conversationsQuery.isLoading ? (
                <p className="py-2 text-xs text-muted-foreground">Đang tải lịch sử...</p>
              ) : (conversationsQuery.data?.items.length ?? 0) === 0 ? (
                <p className="py-2 text-xs text-muted-foreground">Chưa có cuộc trò chuyện nào được lưu.</p>
              ) : (
                <div className="space-y-1">
                  {(conversationsQuery.data?.items ?? []).map((conv) => (
                    <button
                      key={conv.id}
                      type="button"
                      disabled={loadingConvId === conv.id}
                      onClick={() => void handleSelectConversation(conv.id)}
                      className={`flex w-full items-center justify-between rounded-xl px-2.5 py-1.5 text-left text-xs transition-colors ${conversationId === conv.id
                          ? 'bg-primary/10 font-medium text-primary'
                          : 'bg-background/80 text-foreground hover:bg-background'
                        }`}
                    >
                      <span className="truncate pr-2">{conv.title}</span>
                      <span className="shrink-0 text-[10px] text-muted-foreground">
                        {loadingConvId === conv.id ? '...' : formatShortTime(conv.updatedAt)}
                      </span>
                    </button>
                  ))}
                </div>
              )}
            </div>
          )}

          {/* Messages Area */}
          <div
            ref={scrollRef}
            className="flex-1 space-y-3.5 overflow-y-auto bg-gradient-to-b from-muted/20 to-background px-4 py-4 text-sm"
          >
            {messages.length === 0 ? (
              <div className="space-y-4 py-2">
                <div className="rounded-2xl border border-indigo-500/15 bg-gradient-to-br from-blue-500/8 via-indigo-500/5 to-violet-500/8 p-4">
                  <div className="flex items-center gap-2 text-sm font-semibold text-foreground">
                    <span className="flex size-7 items-center justify-center rounded-xl bg-gradient-to-br from-blue-600 to-indigo-600 text-white shadow-sm">
                      <Bot className="size-4" />
                    </span>
                    Chào {greetingName}! 👋
                  </div>
                  <p className="mt-2 text-xs leading-relaxed text-muted-foreground">
                    Tôi có thể tra cứu tồn kho thực tế, kiểm tra lô sắp hết hạn FEFO, đơn chờ duyệt và đề xuất nhập hàng theo đúng quyền của bạn.
                  </p>
                </div>

                <div className="space-y-2">
                  <p className="px-0.5 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                    Hỏi nhanh theo trang hiện tại
                  </p>
                  <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                    {promptCards.map((card) => (
                      <button
                        key={card.label}
                        type="button"
                        onClick={() => handleSend(card.prompt)}
                        className={`group flex flex-col items-start gap-1 rounded-2xl border p-3 text-left transition-all hover:-translate-y-0.5 hover:shadow-sm ${card.tone}`}
                      >
                        <div className="flex items-center gap-1.5 text-xs font-semibold">
                          <PromptIcon type={card.icon} />
                          <span>{card.label}</span>
                        </div>
                        <p className="line-clamp-2 text-[11px] leading-snug text-muted-foreground group-hover:text-foreground">
                          {card.prompt}
                        </p>
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            ) : (
              messages.map((msg) => (
                <div
                  key={msg.id}
                  className={`flex flex-col ${msg.role === 'USER' ? 'items-end' : 'items-start'
                    }`}
                >
                  <div
                    className={`group relative max-w-[90%] rounded-2xl px-3.5 py-2.5 text-xs leading-relaxed shadow-xs ${msg.role === 'USER'
                        ? 'rounded-br-md bg-gradient-to-br from-blue-600 to-indigo-600 text-white'
                        : 'rounded-bl-md border border-border/80 bg-card text-foreground'
                      }`}
                  >
                    {msg.role === 'USER' ? (
                      <p className="whitespace-pre-wrap">{msg.content}</p>
                    ) : (
                      <FormattedMessage content={msg.content} />
                    )}

                    {/* Compact Data Tables from AI */}
                    {msg.dataTables && msg.dataTables.length > 0 && (
                      <div className="mt-2.5 space-y-2">
                        {msg.dataTables.map((tbl, tIdx) => (
                          <div
                            key={`${tbl.title}-${tIdx}`}
                            className="overflow-x-auto rounded-xl border border-border bg-muted/20"
                          >
                            <div className="border-b border-border bg-muted/50 px-2.5 py-1.5 text-[11px] font-semibold">
                              {tbl.title}
                            </div>
                            <table className="w-full text-[11px]">
                              <thead>
                                <tr className="border-b border-border/70 text-left text-muted-foreground">
                                  {tbl.columns.map((col, cIdx) => (
                                    <th key={cIdx} className="px-2 py-1 font-medium">
                                      {col}
                                    </th>
                                  ))}
                                </tr>
                              </thead>
                              <tbody>
                                {tbl.rows.slice(0, 6).map((row, rIdx) => (
                                  <tr key={rIdx} className="border-b border-border/40 last:border-0">
                                    {row.map((cell, cIdx) => (
                                      <td key={cIdx} className="px-2 py-1">
                                        {cell}
                                      </td>
                                    ))}
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        ))}
                      </div>
                    )}

                    {/* Actionable Copilot Buttons (Human-in-the-loop) */}
                    {msg.role === 'ASSISTANT' &&
                      msg.proposedActions &&
                      msg.proposedActions.length > 0 && (
                        <div className="mt-2.5 flex flex-wrap gap-1.5">
                          {msg.proposedActions.map((act, aIdx) => (
                            <button
                              key={`${act.action_type}-${aIdx}`}
                              type="button"
                              onClick={() => {
                                const tab = typeof act.payload?.tab === 'string' ? act.payload.tab : ''
                                const subtab = typeof act.payload?.subtab === 'string' ? act.payload.subtab : ''
                                const qs = tab
                                  ? `?tab=${encodeURIComponent(tab)}${subtab ? `&subtab=${encodeURIComponent(subtab)}` : ''}`
                                  : ''
                                setOpen(false)
                                navigate(`${act.route}${qs}`)
                              }}
                              className="inline-flex items-center gap-1 rounded-lg bg-primary/10 px-2.5 py-1 text-[11px] font-semibold text-primary transition-colors hover:bg-primary/20"
                            >
                              <ExternalLink className="size-3" />
                              {act.label}
                            </button>
                          ))}
                        </div>
                      )}

                    {/* Metadata & Copy Row on Assistant Messages */}
                    {msg.role === 'ASSISTANT' && (
                      <div className="mt-2 flex flex-wrap items-center justify-between gap-1.5 border-t border-border/60 pt-1.5">
                        <div className="flex flex-wrap items-center gap-1">
                          {(msg.usedScopes ?? []).map((sc) => (
                            <span
                              key={sc}
                              className="rounded-md bg-primary/10 px-1.5 py-0.5 text-[10px] font-medium text-primary"
                            >
                              {sc}
                            </span>
                          ))}
                          {msg.llmProvider && (
                            <span
                              className={`rounded-md px-1.5 py-0.5 text-[10px] font-medium ${msg.llmUsed
                                  ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-400'
                                  : 'bg-muted text-muted-foreground'
                                }`}
                            >
                              {msg.llmUsed ? `AI · ${msg.llmProvider}` : 'Dữ liệu nội bộ'}
                            </span>
                          )}
                          {(msg.deniedScopes ?? []).map((sc) => (
                            <span
                              key={sc}
                              className="inline-flex items-center gap-0.5 rounded-md bg-destructive/10 px-1.5 py-0.5 text-[10px] font-medium text-destructive"
                            >
                              <ShieldAlert className="size-2.5" />
                              Thiếu quyền: {sc}
                            </span>
                          ))}
                        </div>

                        <button
                          type="button"
                          onClick={() => void handleCopy(msg.id, msg.content)}
                          className="inline-flex items-center gap-1 rounded-md px-1.5 py-0.5 text-[10px] text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                          title="Sao chép câu trả lời"
                        >
                          {copiedId === msg.id ? (
                            <>
                              <Check className="size-3 text-emerald-600" />
                              <span className="text-emerald-600">Đã chép</span>
                            </>
                          ) : (
                            <>
                              <Copy className="size-3" />
                              <span>Chép</span>
                            </>
                          )}
                        </button>
                      </div>
                    )}
                  </div>

                  {/* Timestamp */}
                  <span className="mt-1 px-1 text-[10px] text-muted-foreground/80">
                    {formatShortTime(msg.createdAt)}
                  </span>

                  {/* Follow-up suggestions */}
                  {msg.role === 'ASSISTANT' &&
                    msg.suggestions &&
                    msg.suggestions.length > 0 && (
                      <div className="mt-1.5 flex max-w-[92%] flex-wrap gap-1.5">
                        {msg.suggestions.slice(0, 3).map((sug) => (
                          <button
                            key={sug}
                            type="button"
                            disabled={askMutation.isPending}
                            onClick={() => handleSend(sug)}
                            className="rounded-full border border-indigo-500/20 bg-indigo-500/5 px-2.5 py-1 text-[11px] font-medium text-indigo-700 transition-colors hover:border-indigo-500/40 hover:bg-indigo-500/10 dark:text-indigo-300"
                          >
                            ✨ {sug}
                          </button>
                        ))}
                      </div>
                    )}
                </div>
              ))
            )}

            {/* Friendly 3-dot Typing Indicator */}
            {askMutation.isPending && (
              <div className="flex items-start">
                <div className="flex items-center gap-2 rounded-2xl rounded-bl-md border border-border/80 bg-card px-3.5 py-2.5 text-xs text-muted-foreground shadow-xs">
                  <span className="flex items-center gap-1">
                    <span className="size-1.5 animate-bounce rounded-full bg-indigo-500 [animation-delay:-0.25s]" />
                    <span className="size-1.5 animate-bounce rounded-full bg-indigo-500 [animation-delay:-0.12s]" />
                    <span className="size-1.5 animate-bounce rounded-full bg-indigo-500" />
                  </span>
                  <span>Trợ lý AI đang phân tích dữ liệu...</span>
                </div>
              </div>
            )}
          </div>

          {/* Modern Pill Input Footer */}
          <div className="border-t border-border/80 bg-card p-3">
            <div className="flex items-end gap-2 rounded-2xl border border-input bg-muted/35 p-1.5 pl-3 transition-colors focus-within:border-indigo-500 focus-within:bg-background focus-within:ring-2 focus-within:ring-indigo-500/15">
              <textarea
                rows={1}
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault()
                    handleSend()
                  }
                }}
                placeholder="Hỏi Trợ lý AI bất cứ điều gì về kho hàng..."
                disabled={askMutation.isPending}
                className="max-h-24 min-h-[34px] flex-1 resize-none bg-transparent py-1.5 text-xs text-foreground outline-none placeholder:text-muted-foreground"
              />
              <button
                type="button"
                disabled={!question.trim() || askMutation.isPending}
                onClick={() => handleSend()}
                aria-label="Gửi câu hỏi"
                className="flex size-9 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-blue-600 to-indigo-600 text-white shadow-sm transition-all hover:brightness-110 disabled:opacity-45 disabled:hover:brightness-100"
              >
                <Send className="size-4" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Modern Floating Gradient Trigger Button */}
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-label={open ? 'Đóng Trợ lý AI' : 'Mở hộp thoại Trợ lý AI'}
        className="group relative flex items-center gap-2 rounded-full bg-gradient-to-r from-blue-600 via-indigo-600 to-violet-600 px-4 py-3 text-sm font-medium text-white shadow-[0_10px_28px_-6px_rgba(79,70,229,0.55)] transition-all hover:scale-[1.04] hover:shadow-[0_14px_34px_-6px_rgba(79,70,229,0.7)] active:scale-[0.97]"
      >
        {open ? (
          <X className="size-5" />
        ) : (
          <>
            <Sparkles className="size-4 transition-transform group-hover:rotate-12" />
            <span className="hidden sm:inline">Trợ lý AI</span>
            <span className="size-2 rounded-full bg-emerald-400 ring-2 ring-white/30" />
          </>
        )}
      </button>
    </div>
  )
}
