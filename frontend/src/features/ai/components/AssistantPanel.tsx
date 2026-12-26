import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  Bot,
  Lock,
  MessageSquarePlus,
  Send,
  ShieldCheck,
  Trash2,
} from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { cn } from 'cn'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { formatDateTime } from '@/design-system/tokens'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import {
  askAiAssistantApi,
  deleteConversationApi,
  getConversationMessagesApi,
  listConversationsApi,
} from '../api/ai.api'

const assistantSchema = z.object({
  question: z
    .string()
    .trim()
    .min(2, 'Vui lòng nhập câu hỏi (tối thiểu 2 ký tự)')
    .max(1200, 'Câu hỏi tối đa 1200 ký tự'),
  warehouseId: z.string().optional(),
})

const QUICK_PROMPTS = [
  'Tổng quan tình hình tồn kho hiện tại?',
  'Những sản phẩm nào đang có tồn kho thấp hoặc hết hàng?',
  'Những đơn mua hàng nào đang chờ duyệt hoặc chưa nhận đủ?',
  'Những đơn bán hàng nào chưa xuất kho?',
  'Sản phẩm nào tồn kho lâu chưa xuất?',
]

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function AssistantPanel({ warehouses }: { warehouses: readonly WarehouseItem[] }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [activeConversationId, setActiveConversationId] = useState<number | null>(null)
  const [deleteTargetId, setDeleteTargetId] = useState<number | null>(null)

  const form = useForm({
    resolver: zodResolver(assistantSchema),
    defaultValues: {
      question: '',
      warehouseId: '',
    },
  })

  const conversationsQuery = useQuery({
    queryKey: ['ai', 'conversations'],
    queryFn: () => listConversationsApi({ page: 0, size: 25 }),
  })

  const messagesQuery = useQuery({
    queryKey: ['ai', 'conversation-messages', activeConversationId],
    queryFn: () => getConversationMessagesApi(activeConversationId as number),
    enabled: activeConversationId !== null,
  })

  const chatMutation = useMutation({
    mutationFn: askAiAssistantApi,
    onSuccess: (response) => {
      form.setValue('question', '')
      if (response.conversation_id) {
        setActiveConversationId(response.conversation_id)
      }
      void queryClient.invalidateQueries({ queryKey: ['ai', 'conversations'] })
      if (response.conversation_id) {
        void queryClient.invalidateQueries({
          queryKey: ['ai', 'conversation-messages', response.conversation_id],
        })
      }
    },
    onError: (err) => {
      toast.error(normalizeApiError(err).message)
    },
  })

  const deleteMutation = useMutation({
    mutationFn: deleteConversationApi,
    onSuccess: (_res, deletedId) => {
      toast.success('Đã xóa hội thoại')
      if (activeConversationId === deletedId) {
        setActiveConversationId(null)
      }
      setDeleteTargetId(null)
      void queryClient.invalidateQueries({ queryKey: ['ai', 'conversations'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const handleSubmit = form.handleSubmit((values) => {
    chatMutation.mutate({
      question: values.question,
      warehouseId: values.warehouseId ? Number(values.warehouseId) : undefined,
      conversationId: activeConversationId ?? undefined,
    })
  })

  const askQuickPrompt = (promptText: string) => {
    form.setValue('question', promptText)
    const warehouseIdVal = form.getValues('warehouseId')
    chatMutation.mutate({
      question: promptText,
      warehouseId: warehouseIdVal ? Number(warehouseIdVal) : undefined,
      conversationId: activeConversationId ?? undefined,
    })
  }

  const messages = messagesQuery.data ?? []
  const conversations = conversationsQuery.data?.items ?? []

  return (
    <div className="grid gap-4 lg:grid-cols-12">
      {/* Left: Saved Conversation List */}
      <Card className="lg:col-span-4 xl:col-span-3">
        <CardHeader className="flex flex-row items-center justify-between pb-2">
          <div>
            <CardTitle className="text-sm font-bold">Lịch sử hội thoại</CardTitle>
            <CardDescription className="text-xs">Riêng tư theo tài khoản</CardDescription>
          </div>
          <Button
            size="xs"
            variant="outline"
            onClick={() => setActiveConversationId(null)}
          >
            <MessageSquarePlus className="size-3.5" />
            Mới
          </Button>
        </CardHeader>
        <CardContent className="space-y-1.5">
          {conversationsQuery.isLoading ? (
            <p className="py-6 text-center text-xs text-muted-foreground">Đang tải...</p>
          ) : conversations.length === 0 ? (
            <p className="py-6 text-center text-xs text-muted-foreground">
              Chưa có hội thoại nào. Đặt câu hỏi đầu tiên bên phải.
            </p>
          ) : (
            conversations.map((conv) => (
              <div
                key={conv.id}
                className={cn(
                  'group flex items-center justify-between gap-2 rounded-xl border px-3 py-2 text-xs transition-colors',
                  activeConversationId === conv.id
                    ? 'border-primary/40 bg-primary/10 text-primary'
                    : 'border-border/60 bg-muted/20 hover:bg-muted/50',
                )}
              >
                <button
                  type="button"
                  onClick={() => setActiveConversationId(conv.id)}
                  className="min-w-0 flex-1 text-left"
                >
                  <p className="truncate font-semibold">{conv.title}</p>
                  <p className="text-[10px] text-muted-foreground">
                    {formatDateTime(conv.updatedAt)}
                  </p>
                </button>
                <button
                  type="button"
                  aria-label="Xóa hội thoại"
                  onClick={() => setDeleteTargetId(conv.id)}
                  className="rounded p-1 text-muted-foreground opacity-70 hover:bg-destructive/10 hover:text-destructive group-hover:opacity-100"
                >
                  <Trash2 className="size-3.5" />
                </button>
              </div>
            ))
          )}
        </CardContent>
      </Card>

      {/* Right: Chatbox & Grounded Tables */}
      <div className="space-y-4 lg:col-span-8 xl:col-span-9">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base font-bold">
              <Bot className="size-4 text-primary" />
              Trợ lý AI chuỗi cung ứng ISCMS
            </CardTitle>
            <CardDescription>
              Trả lời bằng tiếng Việt dựa hoàn toàn trên dữ liệu MySQL được cấp quyền (không bịa số liệu, tách biệt từng user & kho).
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="max-h-[460px] space-y-3 overflow-y-auto rounded-2xl border border-border/70 bg-muted/20 p-4">
              {activeConversationId === null && messages.length === 0 ? (
                <div className="py-10 text-center text-sm text-muted-foreground">
                  Chọn một gợi ý nhanh bên dưới hoặc nhập câu hỏi để bắt đầu hội thoại mới.
                </div>
              ) : messagesQuery.isLoading ? (
                <div className="py-10 text-center text-xs text-muted-foreground">
                  Đang tải nội dung hội thoại...
                </div>
              ) : (
                messages.map((msg) => (
                  <div
                    key={msg.id}
                    className={cn(
                      'rounded-2xl border p-3.5 text-sm',
                      msg.role === 'USER'
                        ? 'ml-auto max-w-[85%] border-primary/25 bg-primary/10 text-foreground'
                        : 'mr-auto max-w-[95%] border-border/80 bg-card text-foreground shadow-2xs',
                    )}
                  >
                    <div className="mb-1.5 flex flex-wrap items-center justify-between gap-2 text-[11px] text-muted-foreground">
                      <span className="font-semibold">
                        {msg.role === 'USER' ? 'Bạn' : 'Trợ lý AI ISCMS'}
                      </span>
                      <div className="flex flex-wrap items-center gap-1.5">
                        {msg.role === 'ASSISTANT' &&
                          msg.usedScopes.map((scope) => (
                            <Badge key={scope} variant="secondary" className="gap-1 text-[10px]">
                              <ShieldCheck className="size-2.5 text-success" />
                              {scope}
                            </Badge>
                          ))}
                        {msg.role === 'ASSISTANT' &&
                          msg.deniedScopes.map((scope) => (
                            <Badge
                              key={scope}
                              variant="outline"
                              className="gap-1 text-[10px] text-muted-foreground"
                            >
                              <Lock className="size-2.5" />
                              Ẩn: {scope}
                            </Badge>
                          ))}
                        <span>{formatDateTime(msg.createdAt)}</span>
                      </div>
                    </div>

                    <p className="whitespace-pre-line leading-relaxed">{msg.content}</p>

                    {msg.dataTables?.map((table, tIdx) => (
                      <div key={`${table.title}-${tIdx}`} className="mt-3 overflow-x-auto rounded-xl border">
                        <p className="border-b bg-muted/40 px-3 py-1.5 text-xs font-semibold">
                          {table.title}
                        </p>
                        <table className="w-full text-left text-xs">
                          <thead>
                            <tr className="border-b bg-muted/20 text-[11px] text-muted-foreground">
                              {table.columns.map((col) => (
                                <th key={col} className="px-2.5 py-1.5 font-semibold">
                                  {col}
                                </th>
                              ))}
                            </tr>
                          </thead>
                          <tbody>
                            {table.rows.map((row, rIdx) => (
                              <tr key={rIdx} className="border-b last:border-0">
                                {row.map((cell, cIdx) => (
                                  <td key={cIdx} className="px-2.5 py-1.5 tabular-nums">
                                    {cell}
                                  </td>
                                ))}
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    ))}

                    {msg.role === 'ASSISTANT' && msg.proposedActions && msg.proposedActions.length > 0 && (
                      <div className="mt-3 flex flex-wrap gap-2">
                        {msg.proposedActions.map((act, aIdx) => (
                          <Button
                            key={`${act.action_type}-${aIdx}`}
                            type="button"
                            size="xs"
                            variant="secondary"
                            onClick={() => {
                              const tab = typeof act.payload?.tab === 'string' ? act.payload.tab : ''
                              const subtab = typeof act.payload?.subtab === 'string' ? act.payload.subtab : ''
                              const qs = tab
                                ? `?tab=${encodeURIComponent(tab)}${subtab ? `&subtab=${encodeURIComponent(subtab)}` : ''}`
                                : ''
                              navigate(`${act.route}${qs}`)
                            }}
                          >
                            {act.label}
                          </Button>
                        ))}
                      </div>
                    )}

                    {msg.role === 'ASSISTANT' && msg.suggestions.length > 0 && (
                      <div className="mt-3 flex flex-wrap gap-1.5 border-t pt-2.5">
                        {msg.suggestions.map((s) => (
                          <Button
                            key={s}
                            type="button"
                            variant="ghost"
                            size="xs"
                            disabled={chatMutation.isPending}
                            onClick={() => askQuickPrompt(s)}
                          >
                            {s}
                          </Button>
                        ))}
                      </div>
                    )}
                  </div>
                ))
              )}
            </div>

            <form onSubmit={handleSubmit} className="flex flex-col gap-3 sm:flex-row">
              <select {...form.register('warehouseId')} className={`${selectClass} sm:w-48`}>
                <option value="">Toàn phạm vi được cấp</option>
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name}
                  </option>
                ))}
              </select>

              <div className="flex-1 space-y-1">
                <Input
                  placeholder="Hỏi về tồn kho, đơn mua, đơn bán, hàng tồn lâu..."
                  {...form.register('question')}
                />
                {form.formState.errors.question && (
                  <p className="text-xs text-destructive">
                    {form.formState.errors.question.message}
                  </p>
                )}
              </div>

              <Button type="submit" disabled={chatMutation.isPending} className="shrink-0">
                <Send className="size-4" />
                {chatMutation.isPending ? 'Đang xử lý...' : 'Gửi'}
              </Button>
            </form>

            <div className="flex flex-wrap gap-1.5">
              {QUICK_PROMPTS.map((q) => (
                <Button
                  key={q}
                  type="button"
                  variant="outline"
                  size="xs"
                  disabled={chatMutation.isPending}
                  onClick={() => askQuickPrompt(q)}
                >
                  {q}
                </Button>
              ))}
            </div>
          </CardContent>
        </Card>
      </div>

      <ConfirmDialog
        open={deleteTargetId !== null}
        onOpenChange={(open) => {
          if (!open) setDeleteTargetId(null)
        }}
        title="Xóa hội thoại AI?"
        description="Toàn bộ tin nhắn trong cuộc hội thoại này sẽ bị xóa vĩnh viễn."
        confirmLabel="Xóa hội thoại"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTargetId !== null) {
            deleteMutation.mutate(deleteTargetId)
          }
        }}
      />
    </div>
  )
}
