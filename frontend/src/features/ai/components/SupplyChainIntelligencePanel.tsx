import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import {
  ArrowLeftRight,
  Award,
  CalendarClock,
  Layers,
  RefreshCw,
  ShieldAlert,
} from 'lucide-react'
import { EmptyState } from '@/components/common/EmptyState'
import { ErrorState } from '@/components/common/ErrorState'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { formatCurrency, formatNumber } from '@/design-system/tokens'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import {
  fetchAbcXyzApi,
  fetchExpiryRiskApi,
  fetchRebalancingApi,
  fetchShrinkageAuditApi,
  fetchSupplierScorecardApi,
} from '../api/ai.api'

type SubTab = 'expiry' | 'rebalancing' | 'suppliers' | 'abcxyz' | 'shrinkage'

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function SupplyChainIntelligencePanel({
  warehouses,
  initialSubTab = 'expiry',
}: {
  warehouses: readonly WarehouseItem[]
  initialSubTab?: SubTab
}) {
  const navigate = useNavigate()
  const [subTab, setSubTab] = useState<SubTab>(initialSubTab)
  const [warehouseId, setWarehouseId] = useState('')
  const [expiryHorizon, setExpiryHorizon] = useState(60)

  const whNum = warehouseId ? Number(warehouseId) : undefined

  const expiryQuery = useQuery({
    queryKey: ['ai', 'expiry-risk', whNum, expiryHorizon],
    queryFn: () => fetchExpiryRiskApi({ warehouseId: whNum, horizonDays: expiryHorizon }),
    enabled: subTab === 'expiry',
  })

  const rebalancingQuery = useQuery({
    queryKey: ['ai', 'rebalancing'],
    queryFn: fetchRebalancingApi,
    enabled: subTab === 'rebalancing',
  })

  const supplierQuery = useQuery({
    queryKey: ['ai', 'supplier-scorecard'],
    queryFn: fetchSupplierScorecardApi,
    enabled: subTab === 'suppliers',
  })

  const abcXyzQuery = useQuery({
    queryKey: ['ai', 'abc-xyz', whNum],
    queryFn: () => fetchAbcXyzApi({ warehouseId: whNum }),
    enabled: subTab === 'abcxyz',
  })

  const shrinkageQuery = useQuery({
    queryKey: ['ai', 'shrinkage', whNum],
    queryFn: () => fetchShrinkageAuditApi({ warehouseId: whNum, lookbackDays: 90 }),
    enabled: subTab === 'shrinkage',
  })

  const navItems: { key: SubTab; label: string; icon: typeof CalendarClock }[] = [
    { key: 'expiry', label: 'Rủi ro hết hạn FEFO', icon: CalendarClock },
    { key: 'rebalancing', label: 'Điều chuyển liên kho', icon: ArrowLeftRight },
    { key: 'suppliers', label: 'Chấm điểm NCC', icon: Award },
    { key: 'abcxyz', label: 'Phân loại ABC-XYZ', icon: Layers },
    { key: 'shrinkage', label: 'Kiểm soát thất thoát', icon: ShieldAlert },
  ]

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-1.5">
          {navItems.map((item) => {
            const Icon = item.icon
            const active = subTab === item.key
            return (
              <Button
                key={item.key}
                type="button"
                size="sm"
                variant={active ? 'default' : 'outline'}
                onClick={() => setSubTab(item.key)}
                className="gap-1.5"
              >
                <Icon className="size-3.5" />
                {item.label}
              </Button>
            )
          })}
        </div>

        {(subTab === 'expiry' || subTab === 'abcxyz' || subTab === 'shrinkage') && (
          <div className="flex items-center gap-2">
            <select
              value={warehouseId}
              onChange={(e) => setWarehouseId(e.target.value)}
              className={selectClass}
            >
              <option value="">Tất cả kho</option>
              {warehouses.map((w) => (
                <option key={w.id} value={w.id}>
                  {w.name}
                </option>
              ))}
            </select>
            {subTab === 'expiry' && (
              <select
                value={expiryHorizon}
                onChange={(e) => setExpiryHorizon(Number(e.target.value))}
                className={selectClass}
              >
                <option value={30}>30 ngày tới</option>
                <option value={60}>60 ngày tới</option>
                <option value={90}>90 ngày tới</option>
              </select>
            )}
          </div>
        )}
      </div>

      {/* 1. Expiry Risk & FEFO */}
      {subTab === 'expiry' && (
        <Card>
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base font-bold">
                Dự báo rủi ro hết hạn & Tối ưu FEFO
              </CardTitle>
              <CardDescription>
                So sánh tồn từng lô với tốc độ bán trung bình để phát hiện lượng hàng có nguy cơ hủy trước hạn sử dụng.
              </CardDescription>
            </div>
            <Button variant="outline" size="xs" onClick={() => expiryQuery.refetch()}>
              <RefreshCw className="size-3.5" />
              Làm mới
            </Button>
          </CardHeader>
          <CardContent>
            {expiryQuery.isLoading ? (
              <p className="py-8 text-center text-xs text-muted-foreground">Đang phân tích lô cận hạn...</p>
            ) : expiryQuery.error ? (
              <ErrorState
                message={normalizeApiError(expiryQuery.error).message}
                onRetry={() => expiryQuery.refetch()}
              />
            ) : (expiryQuery.data?.items.length ?? 0) === 0 ? (
              <EmptyState
                title="Không có lô hàng rủi ro hết hạn"
                description={`Không phát hiện lô hàng nào có nguy cơ tồn cận hạn trong ${expiryHorizon} ngày tới.`}
              />
            ) : (
              <div className="space-y-4">
                <div className="grid gap-3 sm:grid-cols-3">
                  <div className="rounded-xl border bg-muted/20 p-3">
                    <p className="text-xs text-muted-foreground">Số lô có rủi ro</p>
                    <p className="mt-1 font-heading text-xl font-bold tabular-nums">
                      {formatNumber(expiryQuery.data?.items.length ?? 0)}
                    </p>
                  </div>
                  <div className="rounded-xl border bg-muted/20 p-3">
                    <p className="text-xs text-muted-foreground">Tổng lượng nguy cơ hủy</p>
                    <p className="mt-1 font-heading text-xl font-bold text-destructive tabular-nums">
                      {formatNumber(expiryQuery.data?.total_at_risk_quantity ?? 0)}
                    </p>
                  </div>
                  <div className="rounded-xl border bg-muted/20 p-3">
                    <p className="text-xs text-muted-foreground">Giá trị tổn thất ước tính</p>
                    <p className="mt-1 font-heading text-xl font-bold text-warning tabular-nums">
                      {formatCurrency(expiryQuery.data?.total_estimated_loss_value ?? 0)}
                    </p>
                  </div>
                </div>

                <div className="overflow-x-auto rounded-xl border">
                  <table className="w-full text-left text-xs">
                    <thead>
                      <tr className="border-b bg-muted/30 text-muted-foreground">
                        <th className="px-3 py-2">Mức độ</th>
                        <th className="px-3 py-2">SKU / Lô</th>
                        <th className="px-3 py-2">Kho</th>
                        <th className="px-3 py-2">HSD (Còn lại)</th>
                        <th className="px-3 py-2 text-right">Tồn lô</th>
                        <th className="px-3 py-2 text-right">Rủi ro hủy</th>
                        <th className="px-3 py-2">Hành động đề xuất</th>
                      </tr>
                    </thead>
                    <tbody>
                      {expiryQuery.data?.items.map((item, idx) => (
                        <tr key={`${item.sku}-${item.lot_number}-${idx}`} className="border-b last:border-0">
                          <td className="px-3 py-2">
                            <StatusBadge status={item.risk_level} />
                          </td>
                          <td className="px-3 py-2">
                            <p className="font-mono font-semibold">{item.sku}</p>
                            <p className="text-muted-foreground">
                              {item.product_name} · Lô {item.lot_number}
                            </p>
                          </td>
                          <td className="px-3 py-2">{item.warehouse_name}</td>
                          <td className="px-3 py-2 tabular-nums">
                            {item.expiry_date} ({item.days_until_expiry}d)
                          </td>
                          <td className="px-3 py-2 text-right tabular-nums">
                            {formatNumber(item.quantity_on_hand)}
                          </td>
                          <td className="px-3 py-2 text-right font-semibold text-destructive tabular-nums">
                            {formatNumber(item.at_risk_quantity)}
                          </td>
                          <td className="px-3 py-2 max-w-xs">
                            <Badge variant="outline" className="mb-1 text-[10px]">
                              {item.recommended_action}
                            </Badge>
                            <p className="text-[11px] text-muted-foreground">{item.rationale}</p>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      )}

      {/* 2. Inter-Warehouse Rebalancing */}
      {subTab === 'rebalancing' && (
        <Card>
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base font-bold">
                Gợi ý điều chuyển tồn kho liên kho (Inter-Warehouse Rebalancing)
              </CardTitle>
              <CardDescription>
                Tự động ghép kho đang dư thừa (Overstock) với kho đang thiếu hàng cùng SKU để tạo phiếu chuyển kho nội bộ.
              </CardDescription>
            </div>
            <div className="flex gap-2">
              <Button size="xs" onClick={() => navigate('/transfers')}>
                Mở Chuyển kho
              </Button>
              <Button variant="outline" size="xs" onClick={() => rebalancingQuery.refetch()}>
                <RefreshCw className="size-3.5" />
              </Button>
            </div>
          </CardHeader>
          <CardContent>
            {rebalancingQuery.isLoading ? (
              <p className="py-8 text-center text-xs text-muted-foreground">Đang tính toán phương án cân bằng kho...</p>
            ) : rebalancingQuery.error ? (
              <ErrorState
                message={normalizeApiError(rebalancingQuery.error).message}
                onRetry={() => rebalancingQuery.refetch()}
              />
            ) : (rebalancingQuery.data?.suggestions.length ?? 0) === 0 ? (
              <EmptyState
                title="Chưa có cơ hội điều chuyển nội bộ"
                description="Tồn kho giữa các kho hiện đang cân đối hoặc chưa đủ ngưỡng dư thừa để điều chuyển."
              />
            ) : (
              <div className="overflow-x-auto rounded-xl border">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b bg-muted/30 text-muted-foreground">
                      <th className="px-3 py-2">Ưu tiên</th>
                      <th className="px-3 py-2">Sản phẩm</th>
                      <th className="px-3 py-2">Kho xuất (Dư)</th>
                      <th className="px-3 py-2">Kho nhận (Thiếu)</th>
                      <th className="px-3 py-2 text-right">SL đề xuất</th>
                      <th className="px-3 py-2">Lý do</th>
                    </tr>
                  </thead>
                  <tbody>
                    {rebalancingQuery.data?.suggestions.map((s, idx) => (
                      <tr key={`${s.sku}-${idx}`} className="border-b last:border-0">
                        <td className="px-3 py-2">
                          <StatusBadge status={s.priority} />
                        </td>
                        <td className="px-3 py-2">
                          <p className="font-mono font-semibold">{s.sku}</p>
                          <p className="text-muted-foreground">{s.product_name}</p>
                        </td>
                        <td className="px-3 py-2">
                          <p className="font-medium">{s.source_warehouse_name}</p>
                          <p className="text-[11px] text-muted-foreground">
                            Khả dụng: {formatNumber(s.source_available)}
                          </p>
                        </td>
                        <td className="px-3 py-2">
                          <p className="font-medium">{s.target_warehouse_name}</p>
                          <p className="text-[11px] text-muted-foreground">
                            Khả dụng: {formatNumber(s.target_available)}
                          </p>
                        </td>
                        <td className="px-3 py-2 text-right font-heading text-sm font-bold text-primary tabular-nums">
                          {formatNumber(s.suggested_transfer_qty)}
                        </td>
                        <td className="px-3 py-2 max-w-xs text-[11px] text-muted-foreground">
                          {s.rationale}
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

      {/* 3. Supplier Scorecard */}
      {subTab === 'suppliers' && (
        <Card>
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base font-bold">
                Chấm điểm Nhà cung cấp & Dự báo Lead-Time thực tế
              </CardTitle>
              <CardDescription>
                Đánh giá OTIF (giao đúng hạn), Fill Rate và độ ổn định thời gian giao hàng từ lịch sử PO & Phiếu nhập.
              </CardDescription>
            </div>
            <Button variant="outline" size="xs" onClick={() => supplierQuery.refetch()}>
              <RefreshCw className="size-3.5" />
            </Button>
          </CardHeader>
          <CardContent>
            {supplierQuery.isLoading ? (
              <p className="py-8 text-center text-xs text-muted-foreground">Đang chấm điểm nhà cung cấp...</p>
            ) : supplierQuery.error ? (
              <ErrorState
                message={normalizeApiError(supplierQuery.error).message}
                onRetry={() => supplierQuery.refetch()}
              />
            ) : (supplierQuery.data?.suppliers.length ?? 0) === 0 ? (
              <EmptyState title="Chưa có dữ liệu nhà cung cấp" description="Chưa có đơn mua hàng để đánh giá." />
            ) : (
              <div className="overflow-x-auto rounded-xl border">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b bg-muted/30 text-muted-foreground">
                      <th className="px-3 py-2">Hạng</th>
                      <th className="px-3 py-2">Nhà cung cấp</th>
                      <th className="px-3 py-2 text-right">Đơn PO</th>
                      <th className="px-3 py-2 text-right">OTIF %</th>
                      <th className="px-3 py-2 text-right">Fill Rate %</th>
                      <th className="px-3 py-2 text-right">Lead-time TB (±σ)</th>
                      <th className="px-3 py-2 text-right">Điểm tổng</th>
                      <th className="px-3 py-2">Khuyến nghị</th>
                    </tr>
                  </thead>
                  <tbody>
                    {supplierQuery.data?.suppliers.map((sup) => (
                      <tr key={sup.supplier_id} className="border-b last:border-0">
                        <td className="px-3 py-2">
                          <Badge variant={sup.tier === 'A' ? 'default' : sup.tier === 'D' ? 'destructive' : 'secondary'}>
                            Tier {sup.tier}
                          </Badge>
                        </td>
                        <td className="px-3 py-2">
                          <p className="font-semibold">{sup.supplier_name}</p>
                          <p className="font-mono text-[11px] text-muted-foreground">{sup.supplier_code}</p>
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">{sup.total_orders}</td>
                        <td className="px-3 py-2 text-right tabular-nums">{sup.otif_rate_pct}%</td>
                        <td className="px-3 py-2 text-right tabular-nums">{sup.fill_rate_pct}%</td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {sup.predicted_lead_time_days}d (±{sup.lead_time_std_dev})
                        </td>
                        <td className="px-3 py-2 text-right font-heading font-bold tabular-nums">
                          {sup.composite_score}
                        </td>
                        <td className="px-3 py-2 max-w-xs text-[11px] text-muted-foreground">
                          {sup.recommendation}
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

      {/* 4. ABC-XYZ Segmentation */}
      {subTab === 'abcxyz' && (
        <Card>
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base font-bold">
                Phân loại ABC-XYZ & Lịch kiểm kê tuần hoàn (Cycle Counting)
              </CardTitle>
              <CardDescription>
                Kết hợp giá trị tiêu thụ (Pareto A/B/C) và độ biến động nhu cầu CV (X/Y/Z) để gán chính sách tồn kho & tần suất kiểm kê.
              </CardDescription>
            </div>
            <Button variant="outline" size="xs" onClick={() => abcXyzQuery.refetch()}>
              <RefreshCw className="size-3.5" />
            </Button>
          </CardHeader>
          <CardContent className="space-y-4">
            {abcXyzQuery.data && Object.keys(abcXyzQuery.data.segment_counts).length > 0 && (
              <div className="flex flex-wrap gap-2">
                {Object.entries(abcXyzQuery.data.segment_counts).map(([seg, cnt]) => (
                  <Badge key={seg} variant="secondary" className="px-2.5 py-1 text-xs">
                    {seg}: {cnt} SKU
                  </Badge>
                ))}
              </div>
            )}
            {abcXyzQuery.isLoading ? (
              <p className="py-8 text-center text-xs text-muted-foreground">Đang phân nhóm ABC-XYZ...</p>
            ) : abcXyzQuery.error ? (
              <ErrorState
                message={normalizeApiError(abcXyzQuery.error).message}
                onRetry={() => abcXyzQuery.refetch()}
              />
            ) : (
              <div className="overflow-x-auto rounded-xl border">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b bg-muted/30 text-muted-foreground">
                      <th className="px-3 py-2">Nhóm</th>
                      <th className="px-3 py-2">Sản phẩm</th>
                      <th className="px-3 py-2 text-right">Giá trị năm</th>
                      <th className="px-3 py-2 text-right">CV nhu cầu</th>
                      <th className="px-3 py-2">Tần suất kiểm kê</th>
                      <th className="px-3 py-2 text-right">Service Level</th>
                      <th className="px-3 py-2">Chính sách đề xuất</th>
                    </tr>
                  </thead>
                  <tbody>
                    {abcXyzQuery.data?.items.slice(0, 40).map((it) => (
                      <tr key={it.product_id} className="border-b last:border-0">
                        <td className="px-3 py-2">
                          <Badge variant={it.abc_class === 'A' ? 'default' : 'outline'}>
                            {it.segment}
                          </Badge>
                        </td>
                        <td className="px-3 py-2">
                          <p className="font-mono font-semibold">{it.sku}</p>
                          <p className="text-muted-foreground">{it.product_name}</p>
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {formatCurrency(it.annual_value)}
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">{it.demand_cv}</td>
                        <td className="px-3 py-2">
                          <Badge variant="secondary" className="text-[10px]">
                            {it.cycle_count_frequency}
                          </Badge>
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {Math.round(it.recommended_service_level * 100)}%
                        </td>
                        <td className="px-3 py-2 max-w-xs text-[11px] text-muted-foreground">
                          {it.policy_note}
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

      {/* 5. Audit & Shrinkage Intelligence */}
      {subTab === 'shrinkage' && (
        <Card>
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base font-bold">
                Phân tích thất thoát & Bất thường kiểm kê (Audit & Shrinkage AI)
              </CardTitle>
              <CardDescription>
                Phát hiện mẫu hình điều chỉnh giảm tồn lặp lại theo SKU, kho và nhân sự trong 90 ngày gần nhất.
              </CardDescription>
            </div>
            <Button variant="outline" size="xs" onClick={() => shrinkageQuery.refetch()}>
              <RefreshCw className="size-3.5" />
            </Button>
          </CardHeader>
          <CardContent>
            {shrinkageQuery.isLoading ? (
              <p className="py-8 text-center text-xs text-muted-foreground">Đang phân tích lịch sử thất thoát...</p>
            ) : shrinkageQuery.error ? (
              <ErrorState
                message={normalizeApiError(shrinkageQuery.error).message}
                onRetry={() => shrinkageQuery.refetch()}
              />
            ) : (shrinkageQuery.data?.findings.length ?? 0) === 0 ? (
              <EmptyState
                title="Không phát hiện mẫu hình thất thoát bất thường"
                description="Lịch sử điều chỉnh tồn kho 90 ngày qua chưa ghi nhận cụm thất thoát đáng ngờ."
              />
            ) : (
              <div className="space-y-3">
                <div className="rounded-xl border border-destructive/30 bg-destructive/5 px-4 py-2.5 text-xs">
                  Tổng giá trị thất thoát ghi nhận (90 ngày):{' '}
                  <strong className="font-heading text-sm text-destructive">
                    {formatCurrency(shrinkageQuery.data?.total_loss_value ?? 0)}
                  </strong>
                </div>
                {shrinkageQuery.data?.findings.map((f, idx) => (
                  <div key={idx} className="rounded-xl border bg-muted/20 p-3 text-xs space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <StatusBadge status={f.severity} />
                      <Badge variant="outline">{f.pattern_type}</Badge>
                      {f.sku && <span className="font-mono font-semibold">{f.sku}</span>}
                      {f.actor_username && (
                        <span className="font-mono text-muted-foreground">User: {f.actor_username}</span>
                      )}
                      <span className="ml-auto font-semibold text-destructive tabular-nums">
                        {formatCurrency(f.estimated_loss_value)} ({f.occurrence_count} lần)
                      </span>
                    </div>
                    <p className="text-foreground">{f.description}</p>
                    <p className="text-muted-foreground">Khuyến nghị: {f.recommendation}</p>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  )
}
