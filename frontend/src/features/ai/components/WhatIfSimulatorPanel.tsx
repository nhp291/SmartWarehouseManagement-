import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { Flame, Play, Sliders } from 'lucide-react'
import { toast } from 'sonner'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { formatCurrency, formatNumber } from '@/design-system/tokens'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { runWhatIfSimulationApi, type WhatIfResult } from '../api/ai.api'

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function WhatIfSimulatorPanel({ warehouses }: { warehouses: readonly WarehouseItem[] }) {
  const [warehouseId, setWarehouseId] = useState('')
  const [demandPct, setDemandPct] = useState(30) // +30%
  const [leadTimeDelta, setLeadTimeDelta] = useState(5) // +5 days
  const [horizonDays, setHorizonDays] = useState(30)
  const [result, setResult] = useState<WhatIfResult | null>(null)

  const simMutation = useMutation({
    mutationFn: runWhatIfSimulationApi,
    onSuccess: (data) => {
      setResult(data)
      toast.success('Đã hoàn tất mô phỏng kịch bản What-If')
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const runSim = () => {
    simMutation.mutate({
      warehouseId: warehouseId ? Number(warehouseId) : undefined,
      demandMultiplier: Number((1 + demandPct / 100).toFixed(2)),
      leadTimeDeltaDays: leadTimeDelta,
      horizonDays,
    })
  }

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base font-bold">
            <Sliders className="size-4 text-primary" />
            Mô phỏng kịch bản chuỗi cung ứng (What-If Stress Test)
          </CardTitle>
          <CardDescription>
            Thử nghiệm biến động nhu cầu mùa cao điểm hoặc trễ thời gian giao hàng của nhà cung cấp để dự đoán SKU vỡ tồn và ngân sách nhập bổ sung.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-4 md:grid-cols-4">
            <div className="space-y-1.5">
              <label className="text-xs font-semibold">Phạm vi kho</label>
              <select
                value={warehouseId}
                onChange={(e) => setWarehouseId(e.target.value)}
                className={`${selectClass} w-full`}
              >
                <option value="">Toàn phạm vi được cấp</option>
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name}
                  </option>
                ))}
              </select>
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-semibold">
                Biến động nhu cầu:{' '}
                <span className="text-primary">
                  {demandPct >= 0 ? `+${demandPct}%` : `${demandPct}%`}
                </span>
              </label>
              <input
                type="range"
                min={-50}
                max={200}
                step={5}
                value={demandPct}
                onChange={(e) => setDemandPct(Number(e.target.value))}
                className="w-full accent-primary"
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-semibold">
                Trễ Lead-time NCC:{' '}
                <span className="text-warning">
                  {leadTimeDelta >= 0 ? `+${leadTimeDelta}` : leadTimeDelta} ngày
                </span>
              </label>
              <input
                type="range"
                min={-5}
                max={30}
                step={1}
                value={leadTimeDelta}
                onChange={(e) => setLeadTimeDelta(Number(e.target.value))}
                className="w-full accent-primary"
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-semibold">Tầm nhìn mô phỏng</label>
              <select
                value={horizonDays}
                onChange={(e) => setHorizonDays(Number(e.target.value))}
                className={`${selectClass} w-full`}
              >
                <option value={14}>14 ngày</option>
                <option value={30}>30 ngày</option>
                <option value={60}>60 ngày</option>
                <option value={90}>90 ngày</option>
              </select>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button onClick={runSim} disabled={simMutation.isPending} className="gap-1.5">
              <Play className="size-4" />
              {simMutation.isPending ? 'Đang mô phỏng...' : 'Chạy mô phỏng What-If'}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => {
                setDemandPct(50)
                setLeadTimeDelta(7)
                setHorizonDays(30)
              }}
            >
              <Flame className="size-3.5 text-warning" />
              Kịch bản Cao điểm Tết (+50%, trễ 7d)
            </Button>
          </div>
        </CardContent>
      </Card>

      {result && (
        <Card>
          <CardHeader>
            <CardTitle className="text-base font-bold">Kết quả mô phỏng kịch bản</CardTitle>
            <CardDescription>{result.summary}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid gap-3 sm:grid-cols-3">
              <div className="rounded-xl border bg-muted/20 p-3">
                <p className="text-xs text-muted-foreground">SKU/Kho nguy cơ thiếu hụt</p>
                <p className="mt-1 font-heading text-2xl font-bold text-destructive tabular-nums">
                  {formatNumber(result.at_risk_sku_count)}
                </p>
              </div>
              <div className="rounded-xl border bg-muted/20 p-3">
                <p className="text-xs text-muted-foreground">Tổng SL cần nhập bổ sung</p>
                <p className="mt-1 font-heading text-2xl font-bold text-primary tabular-nums">
                  {formatNumber(result.total_additional_units)}
                </p>
              </div>
              <div className="rounded-xl border bg-muted/20 p-3">
                <p className="text-xs text-muted-foreground">Ngân sách dự kiến bổ sung</p>
                <p className="mt-1 font-heading text-2xl font-bold text-warning tabular-nums">
                  {formatCurrency(result.total_budget_impact)}
                </p>
              </div>
            </div>

            {result.impacts.length > 0 && (
              <div className="overflow-x-auto rounded-xl border">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b bg-muted/30 text-muted-foreground">
                      <th className="px-3 py-2">Rủi ro</th>
                      <th className="px-3 py-2">SKU / Sản phẩm</th>
                      <th className="px-3 py-2">Kho</th>
                      <th className="px-3 py-2 text-right">Ngày đủ bán (Gốc)</th>
                      <th className="px-3 py-2 text-right">Ngày đủ bán (Kịch bản)</th>
                      <th className="px-3 py-2 text-right">Cần nhập thêm</th>
                      <th className="px-3 py-2 text-right">Ngân sách</th>
                    </tr>
                  </thead>
                  <tbody>
                    {result.impacts.map((imp) => (
                      <tr key={`${imp.product_id}-${imp.warehouse_id}`} className="border-b last:border-0">
                        <td className="px-3 py-2">
                          <StatusBadge status={imp.risk_level} />
                        </td>
                        <td className="px-3 py-2">
                          <p className="font-mono font-semibold">{imp.sku}</p>
                          <p className="text-muted-foreground">{imp.product_name}</p>
                        </td>
                        <td className="px-3 py-2">{imp.warehouse_name}</td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {imp.baseline_days_of_supply != null ? `${imp.baseline_days_of_supply}d` : '—'}
                        </td>
                        <td className="px-3 py-2 text-right font-semibold text-destructive tabular-nums">
                          {imp.simulated_days_of_supply != null ? `${imp.simulated_days_of_supply}d` : '—'}
                        </td>
                        <td className="px-3 py-2 text-right font-semibold tabular-nums">
                          {formatNumber(imp.additional_order_qty)}
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {formatCurrency(imp.estimated_budget_impact)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  )
}
