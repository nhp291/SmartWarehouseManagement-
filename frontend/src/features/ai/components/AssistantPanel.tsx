import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Bot, Lock, Send, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { askAiAssistantApi, type AssistantResult } from '../api/ai.api'

const assistantSchema = z.object({
  question: z
    .string()
    .trim()
    .min(2, 'Vui lòng nhập câu hỏi (tối thiểu 2 ký tự)')
    .max(1000, 'Câu hỏi tối đa 1000 ký tự'),
  warehouseId: z.string().optional(),
})

interface ConversationTurn {
  id: string
  question: string
  response: AssistantResult
}

const QUICK_PROMPTS = [
  'Tình trạng tồn kho và sản phẩm sắp hết hàng hiện tại?',
  'Tổng quan các đơn mua hàng đang chờ duyệt?',
  'Tóm tắt tình hình đơn bán hàng gần đây?',
  'Đề xuất hành động ưu tiên cho kho hôm nay?',
]

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function AssistantPanel({ warehouses }: { warehouses: readonly WarehouseItem[] }) {
  const [turns, setTurns] = useState<ConversationTurn[]>([])

  const form = useForm({
    resolver: zodResolver(assistantSchema),
    defaultValues: {
      question: '',
      warehouseId: '',
    },
  })

  const mutation = useMutation({
    mutationFn: askAiAssistantApi,
    onSuccess: (response, variables) => {
      setTurns((prev) => [
        {
          id: `${Date.now()}-${prev.length}`,
          question: variables.question,
          response,
        },
        ...prev,
      ])
      form.setValue('question', '')
    },
    onError: (err) => {
      toast.error(normalizeApiError(err).message)
    },
  })

  const handleSubmit = form.handleSubmit((values) => {
    mutation.mutate({
      question: values.question,
      warehouseId: values.warehouseId ? Number(values.warehouseId) : undefined,
    })
  })

  const askQuickPrompt = (promptText: string) => {
    form.setValue('question', promptText)
    const warehouseIdVal = form.getValues('warehouseId')
    mutation.mutate({
      question: promptText,
      warehouseId: warehouseIdVal ? Number(warehouseIdVal) : undefined,
    })
  }

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <Bot className="size-4 text-primary" />
            Trợ lý AI chuỗi cung ứng (Tuân thủ phân quyền RBAC)
          </CardTitle>
          <CardDescription>
            Backend chỉ nạp ngữ cảnh từ các phân hệ mà tài khoản bạn có quyền truy cập; các phân hệ bị từ chối sẽ được hiển thị minh bạch trong phản hồi.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <form onSubmit={handleSubmit} className="flex flex-col gap-3 sm:flex-row">
            <select {...form.register('warehouseId')} className={`${selectClass} sm:w-52`}>
              <option value="">Toàn phạm vi được cấp</option>
              {warehouses.map((w) => (
                <option key={w.id} value={w.id}>
                  {w.name}
                </option>
              ))}
            </select>

            <div className="flex-1 space-y-1">
              <Input
                placeholder="Đặt câu hỏi về tồn kho, đơn mua, đơn bán hoặc báo cáo..."
                {...form.register('question')}
              />
              {form.formState.errors.question && (
                <p className="text-xs text-destructive">
                  {form.formState.errors.question.message}
                </p>
              )}
            </div>

            <Button type="submit" disabled={mutation.isPending} className="shrink-0">
              <Send className="size-4" />
              {mutation.isPending ? 'Đang hỏi...' : 'Gửi câu hỏi'}
            </Button>
          </form>

          <div className="flex flex-wrap gap-2">
            {QUICK_PROMPTS.map((q) => (
              <Button
                key={q}
                type="button"
                variant="outline"
                size="sm"
                disabled={mutation.isPending}
                onClick={() => askQuickPrompt(q)}
              >
                {q}
              </Button>
            ))}
          </div>
        </CardContent>
      </Card>

      {turns.length === 0 ? (
        <Card>
          <CardContent className="py-10 text-center text-sm text-muted-foreground">
            Chưa có câu hỏi nào trong phiên làm việc. Chọn gợi ý nhanh hoặc nhập câu hỏi ở trên.
          </CardContent>
        </Card>
      ) : (
        <div className="space-y-3">
          {turns.map((turn) => (
            <Card key={turn.id}>
              <CardHeader className="pb-2">
                <CardTitle className="text-sm font-semibold">{turn.question}</CardTitle>
                <div className="flex flex-wrap items-center gap-1.5 pt-1">
                  {turn.response.used_scopes.map((scope) => (
                    <Badge key={scope} variant="secondary" className="gap-1 text-xs">
                      <ShieldCheck className="size-3 text-success" />
                      {scope}
                    </Badge>
                  ))}
                  {turn.response.denied_scopes.map((scope) => (
                    <Badge key={scope} variant="outline" className="gap-1 text-xs text-muted-foreground">
                      <Lock className="size-3" />
                      Từ chối: {scope}
                    </Badge>
                  ))}
                </div>
              </CardHeader>
              <CardContent className="space-y-3">
                <p className="whitespace-pre-line text-sm leading-relaxed text-foreground">
                  {turn.response.answer}
                </p>

                {turn.response.suggestions.length > 0 && (
                  <div className="flex flex-wrap gap-1.5 border-t pt-3">
                    <span className="w-full text-xs font-medium text-muted-foreground">
                      Gợi ý tiếp theo:
                    </span>
                    {turn.response.suggestions.map((s) => (
                      <Button
                        key={s}
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-7 text-xs"
                        disabled={mutation.isPending}
                        onClick={() => askQuickPrompt(s)}
                      >
                        {s}
                      </Button>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>
          ))}
        </div>
      )}
    </div>
  )
}
