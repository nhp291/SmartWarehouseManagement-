import { useMemo, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Download, FileSpreadsheet, RotateCcw } from 'lucide-react'
import { toast } from 'sonner'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import {
  formatCurrency,
  formatDate,
  formatDateTime,
  formatNumber,
} from '@/design-system/tokens'
import {
  listCategoriesApi,
  listProductsApi,
} from '@/features/masterdata/api/masterdata.api'
import { listPartnersApi } from '@/features/partners/api/partners.api'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'
import { exportStyledExcel } from '../utils/excelExport'
import {
  exportReportCsvApi,
  fetchInventoryReportApi,
  fetchMovementReportApi,
  fetchPurchaseReportApi,
  fetchSalesReportApi,
  fetchSupplierPerformanceApi,
  type InventoryReportRow,
  type MovementReportRow,
  type PurchaseReportRow,
  type ReportExportType,
  type SalesReportRow,
  type SupplierPerformanceRow,
} from '../api/reports.api'

type ReportTab =
  | 'inventory'
  | 'movements'
  | 'purchases'
  | 'sales'
  | 'supplier-performance'

const TAB_TO_EXPORT: Record<
  Exclude<ReportTab, 'supplier-performance'>,
  ReportExportType
> = {
  inventory: 'INVENTORY',
  movements: 'MOVEMENTS',
  purchases: 'PURCHASES',
  sales: 'SALES',
}

const PAGE_SIZE = 20

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function ReportsPage() {
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const [tab, setTab] = useState<ReportTab>('inventory')
  const [warehouseId, setWarehouseId] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [productId, setProductId] = useState('')
  const [supplierId, setSupplierId] = useState('')
  const [customerId, setCustomerId] = useState('')
  const [movementType, setMovementType] = useState('')
  const [orderStatus, setOrderStatus] = useState('')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [page, setPage] = useState(0)
  const [isExporting, setIsExporting] = useState(false)

  const dateRangeInvalid = Boolean(fromDate && toDate && fromDate > toDate)

  const warehousesQuery = useQuery({
    queryKey: ['reports', 'ref-warehouses'],
    queryFn: () => listWarehousesApi({ page: 0, size: 100 }),
    enabled: hasPermission(PERMISSIONS.WAREHOUSE_READ),
  })

  const categoriesQuery = useQuery({
    queryKey: ['reports', 'ref-categories'],
    queryFn: () => listCategoriesApi({ page: 0, size: 100 }),
    enabled: hasPermission(PERMISSIONS.CATEGORY_READ),
  })

  const productsQuery = useQuery({
    queryKey: ['reports', 'ref-products'],
    queryFn: () => listProductsApi({ page: 0, size: 100 }),
    enabled: hasPermission(PERMISSIONS.PRODUCT_READ),
  })

  const suppliersQuery = useQuery({
    queryKey: ['reports', 'ref-suppliers'],
    queryFn: () => listPartnersApi('suppliers', { page: 0, size: 100 }),
    enabled: hasPermission(PERMISSIONS.SUPPLIER_READ),
  })

  const customersQuery = useQuery({
    queryKey: ['reports', 'ref-customers'],
    queryFn: () => listPartnersApi('customers', { page: 0, size: 100 }),
    enabled: hasPermission(PERMISSIONS.CUSTOMER_READ),
  })

  const parsedWarehouseId = warehouseId ? Number(warehouseId) : undefined
  const parsedCategoryId = categoryId ? Number(categoryId) : undefined
  const parsedProductId = productId ? Number(productId) : undefined
  const parsedSupplierId = supplierId ? Number(supplierId) : undefined
  const parsedCustomerId = customerId ? Number(customerId) : undefined

  const inventoryQuery = useQuery({
    queryKey: [
      'reports',
      'inventory',
      { parsedWarehouseId, parsedCategoryId, parsedProductId },
    ],
    queryFn: () =>
      fetchInventoryReportApi({
        warehouseId: parsedWarehouseId,
        categoryId: parsedCategoryId,
        productId: parsedProductId,
      }),
    enabled: tab === 'inventory',
  })

  const movementQuery = useQuery({
    queryKey: [
      'reports',
      'movements',
      { parsedWarehouseId, parsedProductId, movementType, fromDate, toDate },
    ],
    queryFn: () =>
      fetchMovementReportApi({
        warehouseId: parsedWarehouseId,
        productId: parsedProductId,
        movementType: movementType || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      }),
    enabled: tab === 'movements' && !dateRangeInvalid,
  })

  const purchaseQuery = useQuery({
    queryKey: [
      'reports',
      'purchases',
      { parsedWarehouseId, parsedSupplierId, orderStatus, fromDate, toDate },
    ],
    queryFn: () =>
      fetchPurchaseReportApi({
        warehouseId: parsedWarehouseId,
        supplierId: parsedSupplierId,
        status: orderStatus || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      }),
    enabled: tab === 'purchases' && !dateRangeInvalid,
  })

  const salesQuery = useQuery({
    queryKey: [
      'reports',
      'sales',
      { parsedWarehouseId, parsedCustomerId, orderStatus, fromDate, toDate },
    ],
    queryFn: () =>
      fetchSalesReportApi({
        warehouseId: parsedWarehouseId,
        customerId: parsedCustomerId,
        status: orderStatus || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      }),
    enabled: tab === 'sales' && !dateRangeInvalid,
  })

  const supplierPerfQuery = useQuery({
    queryKey: ['reports', 'supplier-performance', { fromDate, toDate }],
    queryFn: () =>
      fetchSupplierPerformanceApi({
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      }),
    enabled: tab === 'supplier-performance' && !dateRangeInvalid,
  })

  const resetFilters = () => {
    setWarehouseId('')
    setCategoryId('')
    setProductId('')
    setSupplierId('')
    setCustomerId('')
    setMovementType('')
    setOrderStatus('')
    setFromDate('')
    setToDate('')
    setPage(0)
  }

  const handleTabChange = (next: string) => {
    setTab(next as ReportTab)
    setOrderStatus('')
    setPage(0)
  }

  const handleExportCsv = async () => {
    if (tab === 'supplier-performance') return
    if (dateRangeInvalid) {
      toast.error('Từ ngày phải nhỏ hơn hoặc bằng Đến ngày.')
      return
    }
    const exportType = TAB_TO_EXPORT[tab]
    setIsExporting(true)
    try {
      const blob = await exportReportCsvApi({
        type: exportType,
        warehouseId: parsedWarehouseId,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      })
      const url = URL.createObjectURL(blob)
      const anchor = document.createElement('a')
      anchor.href = url
      anchor.download = `iscms-${exportType.toLowerCase()}-report.csv`
      document.body.appendChild(anchor)
      anchor.click()
      anchor.remove()
      URL.revokeObjectURL(url)
      toast.success('Đã xuất file CSV thành công.')
    } catch (err) {
      toast.error(normalizeApiError(err).message)
    } finally {
      setIsExporting(false)
    }
  }

  const inventorySummary = useMemo(() => {
    const rows = inventoryQuery.data ?? []
    return {
      totalRows: rows.length,
      totalOnHand: rows.reduce((acc, r) => acc + r.quantityOnHand, 0),
      totalValue: rows.reduce((acc, r) => acc + r.totalValue, 0),
      lowStockCount: rows.filter(
        (r) => r.minStockLevel > 0 && r.quantityAvailable <= r.minStockLevel,
      ).length,
    }
  }, [inventoryQuery.data])

  const paginate = <T,>(allRows: readonly T[]) => {
    const totalElements = allRows.length
    const totalPages = Math.max(1, Math.ceil(totalElements / PAGE_SIZE))
    const safePage = Math.min(page, totalPages - 1)
    const slice = allRows.slice(safePage * PAGE_SIZE, (safePage + 1) * PAGE_SIZE)
    return { slice, totalElements, totalPages, safePage }
  }

  const inventoryPage = paginate(inventoryQuery.data ?? [])
  const movementPage = paginate(movementQuery.data ?? [])
  const purchasePage = paginate(purchaseQuery.data ?? [])
  const salesPage = paginate(salesQuery.data ?? [])
  const supplierPerfPage = paginate(supplierPerfQuery.data ?? [])

  const handleExportExcel = () => {
    const exportedAt = new Date().toLocaleString('vi-VN')
    const dateSuffix = new Date().toISOString().slice(0, 10)
    const rangeInfo =
      fromDate || toDate ? ` · Khoảng ngày: ${fromDate || '...'} → ${toDate || '...'}` : ''
    const subtitle = `Ngày xuất: ${exportedAt}${rangeInfo} · Hệ thống ISCMS`

    if (tab === 'inventory') {
      const rows = inventoryQuery.data ?? []
      if (!rows.length) return toast.error('Không có dữ liệu tồn kho để xuất')
      exportStyledExcel({
        filename: `ISCMS-Bao-cao-ton-kho-${dateSuffix}.xls`,
        sheetName: 'Bao cao ton kho',
        title: 'ISCMS — BÁO CÁO TỒN KHO HIỆN TẠI',
        subtitle,
        rows,
        columns: [
          { header: 'Mã SKU', width: 95, type: 'string', getValue: (r) => r.sku },
          { header: 'Tên sản phẩm', width: 220, type: 'string', getValue: (r) => r.productName },
          { header: 'Danh mục', width: 145, type: 'string', getValue: (r) => r.categoryName ?? '—' },
          { header: 'Kho hàng', width: 165, type: 'string', getValue: (r) => r.warehouseName },
          { header: 'Thực tồn', width: 85, type: 'number', sum: true, getValue: (r) => r.quantityOnHand },
          { header: 'Giữ chỗ', width: 80, type: 'number', sum: true, getValue: (r) => r.quantityReserved },
          { header: 'Khả dụng', width: 85, type: 'number', sum: true, getValue: (r) => r.quantityAvailable },
          { header: 'Đang chuyển', width: 90, type: 'number', sum: true, getValue: (r) => r.quantityInTransit },
          { header: 'Giá vốn TB (VNĐ)', width: 115, type: 'currency', getValue: (r) => Math.round(r.averageUnitCost) },
          { header: 'Tổng giá trị (VNĐ)', width: 135, type: 'currency', sum: true, getValue: (r) => Math.round(r.totalValue) },
        ],
      })
      toast.success('Đã xuất file Excel báo cáo tồn kho')
      return
    }

    if (tab === 'movements') {
      const rows = movementQuery.data ?? []
      if (!rows.length) return toast.error('Không có dữ liệu biến động để xuất')
      exportStyledExcel({
        filename: `ISCMS-Bao-cao-bien-dong-${dateSuffix}.xls`,
        sheetName: 'Bien dong kho',
        title: 'ISCMS — BÁO CÁO BIẾN ĐỘNG TỒN KHO',
        subtitle,
        rows,
        columns: [
          { header: 'Mã giao dịch', width: 120, type: 'string', getValue: (r) => r.movementCode },
          { header: 'Loại biến động', width: 120, type: 'date', getValue: (r) => r.movementType },
          { header: 'Chứng từ', width: 110, type: 'string', getValue: (r) => r.referenceCode },
          { header: 'Mã SKU', width: 95, type: 'string', getValue: (r) => r.sku },
          { header: 'Tên sản phẩm', width: 200, type: 'string', getValue: (r) => r.productName },
          { header: 'Kho hàng', width: 150, type: 'string', getValue: (r) => r.warehouseName },
          { header: 'Biến động SL', width: 90, type: 'number', sum: true, getValue: (r) => r.quantityDelta },
          { header: 'Đơn giá (VNĐ)', width: 110, type: 'currency', getValue: (r) => Math.round(r.unitCost) },
          { header: 'Người thực hiện', width: 105, type: 'string', getValue: (r) => r.performedBy },
          { header: 'Thời gian', width: 130, type: 'date', getValue: (r) => formatDateTime(r.movementAt) },
        ],
      })
      toast.success('Đã xuất file Excel báo cáo biến động')
      return
    }

    if (tab === 'purchases') {
      const rows = purchaseQuery.data ?? []
      if (!rows.length) return toast.error('Không có dữ liệu mua hàng để xuất')
      exportStyledExcel({
        filename: `ISCMS-Bao-cao-mua-hang-${dateSuffix}.xls`,
        sheetName: 'Bao cao mua hang',
        title: 'ISCMS — BÁO CÁO ĐƠN MUA HÀNG (PO)',
        subtitle,
        rows,
        columns: [
          { header: 'Số đơn PO', width: 115, type: 'string', getValue: (r) => r.poNumber },
          { header: 'Nhà cung cấp', width: 210, type: 'string', getValue: (r) => r.supplierName },
          { header: 'Kho nhập', width: 165, type: 'string', getValue: (r) => r.warehouseName },
          { header: 'Ngày đặt', width: 95, type: 'date', getValue: (r) => formatDate(r.orderDate) },
          { header: 'Trạng thái', width: 120, type: 'date', getValue: (r) => r.status },
          { header: 'Tổng giá trị (VNĐ)', width: 140, type: 'currency', sum: true, getValue: (r) => Math.round(r.totalAmount) },
        ],
      })
      toast.success('Đã xuất file Excel báo cáo mua hàng')
      return
    }

    if (tab === 'sales') {
      const rows = salesQuery.data ?? []
      if (!rows.length) return toast.error('Không có dữ liệu bán hàng để xuất')
      exportStyledExcel({
        filename: `ISCMS-Bao-cao-ban-hang-${dateSuffix}.xls`,
        sheetName: 'Bao cao ban hang',
        title: 'ISCMS — BÁO CÁO ĐƠN BÁN HÀNG (SO)',
        subtitle,
        rows,
        columns: [
          { header: 'Số đơn SO', width: 115, type: 'string', getValue: (r) => r.soNumber },
          { header: 'Khách hàng', width: 210, type: 'string', getValue: (r) => r.customerName },
          { header: 'Kho xuất', width: 165, type: 'string', getValue: (r) => r.warehouseName },
          { header: 'Ngày đặt', width: 95, type: 'date', getValue: (r) => formatDate(r.orderDate) },
          { header: 'Trạng thái', width: 120, type: 'date', getValue: (r) => r.status },
          { header: 'Tổng giá trị (VNĐ)', width: 140, type: 'currency', sum: true, getValue: (r) => Math.round(r.totalAmount) },
        ],
      })
      toast.success('Đã xuất file Excel báo cáo bán hàng')
      return
    }

    const rows = supplierPerfQuery.data ?? []
    if (!rows.length) return toast.error('Không có dữ liệu nhà cung cấp để xuất')
    exportStyledExcel({
      filename: `ISCMS-Hieu-suat-NCC-${dateSuffix}.xls`,
      sheetName: 'Hieu suat NCC',
      title: 'ISCMS — BÁO CÁO HIỆU SUẤT NHÀ CUNG CẤP',
      subtitle,
      rows,
      columns: [
        { header: 'Mã NCC', width: 95, type: 'string', getValue: (r) => r.supplierCode },
        { header: 'Tên nhà cung cấp', width: 230, type: 'string', getValue: (r) => r.supplierName },
        { header: 'Tổng số đơn PO', width: 110, type: 'number', sum: true, getValue: (r) => r.totalOrders },
        { header: 'Đơn hoàn tất nhận', width: 120, type: 'number', sum: true, getValue: (r) => r.receivedOrders },
        {
          header: 'Tỷ lệ hoàn tất (%)',
          width: 115,
          type: 'number',
          getValue: (r) => (r.totalOrders > 0 ? Math.round((r.receivedOrders / r.totalOrders) * 100) : 0),
        },
        { header: 'Tổng giá trị mua (VNĐ)', width: 145, type: 'currency', sum: true, getValue: (r) => Math.round(r.totalSpend) },
      ],
    })
    toast.success('Đã xuất file Excel hiệu suất nhà cung cấp')
  }

  const inventoryColumns: DataTableColumn<InventoryReportRow>[] = [
    {
      key: 'product',
      header: 'Sản phẩm',
      render: (r) => (
        <div>
          <p className="font-medium text-foreground">{r.productName}</p>
          <p className="font-mono text-xs text-muted-foreground">{r.sku}</p>
        </div>
      ),
    },
    {
      key: 'category',
      header: 'Danh mục',
      render: (r) => <span className="text-muted-foreground">{r.categoryName ?? '—'}</span>,
    },
    {
      key: 'warehouse',
      header: 'Kho',
      render: (r) => <span>{r.warehouseName}</span>,
    },
    {
      key: 'onHand',
      header: 'Tồn thực tế',
      className: 'text-right tabular-nums',
      render: (r) => <span className="font-medium">{formatNumber(r.quantityOnHand)}</span>,
    },
    {
      key: 'available',
      header: 'Khả dụng',
      className: 'text-right tabular-nums',
      render: (r) => (
        <span
          className={
            r.minStockLevel > 0 && r.quantityAvailable <= r.minStockLevel
              ? 'font-semibold text-destructive'
              : 'font-medium'
          }
        >
          {formatNumber(r.quantityAvailable)}
        </span>
      ),
    },
    {
      key: 'reserved',
      header: 'Giữ chỗ / Đi đường',
      className: 'text-right tabular-nums text-xs text-muted-foreground',
      render: (r) => (
        <span>
          {formatNumber(r.quantityReserved)} / {formatNumber(r.quantityInTransit)}
        </span>
      ),
    },
    {
      key: 'value',
      header: 'Tổng giá trị',
      className: 'text-right tabular-nums',
      render: (r) => <span className="font-medium">{formatCurrency(r.totalValue)}</span>,
    },
  ]

  const movementColumns: DataTableColumn<MovementReportRow>[] = [
    {
      key: 'code',
      header: 'Mã biến động',
      render: (r) => (
        <div>
          <p className="font-mono text-xs font-medium">{r.movementCode}</p>
          <p className="text-xs text-muted-foreground">{r.referenceCode ?? '—'}</p>
        </div>
      ),
    },
    {
      key: 'type',
      header: 'Loại',
      render: (r) => <StatusBadge status={r.movementType} />,
    },
    {
      key: 'product',
      header: 'Sản phẩm',
      render: (r) => (
        <div>
          <p className="font-medium">{r.productName}</p>
          <p className="font-mono text-xs text-muted-foreground">{r.sku}</p>
        </div>
      ),
    },
    {
      key: 'warehouse',
      header: 'Kho',
      render: (r) => <span>{r.warehouseName}</span>,
    },
    {
      key: 'delta',
      header: 'Thay đổi SL',
      className: 'text-right tabular-nums',
      render: (r) => (
        <span
          className={
            r.quantityDelta >= 0 ? 'font-semibold text-success' : 'font-semibold text-destructive'
          }
        >
          {r.quantityDelta >= 0 ? `+${formatNumber(r.quantityDelta)}` : formatNumber(r.quantityDelta)}
        </span>
      ),
    },
    {
      key: 'unitCost',
      header: 'Đơn giá',
      className: 'text-right tabular-nums',
      render: (r) => <span>{formatCurrency(r.unitCost)}</span>,
    },
    {
      key: 'actor',
      header: 'Người thực hiện / Thời điểm',
      render: (r) => (
        <div className="text-xs">
          <p className="font-medium">{r.performedBy ?? '—'}</p>
          <p className="text-muted-foreground">{formatDateTime(r.movementAt)}</p>
        </div>
      ),
    },
  ]

  const purchaseColumns: DataTableColumn<PurchaseReportRow>[] = [
    {
      key: 'poNumber',
      header: 'Số PO',
      render: (r) => <span className="font-mono text-xs font-semibold">{r.poNumber}</span>,
    },
    {
      key: 'supplier',
      header: 'Nhà cung cấp',
      render: (r) => <span className="font-medium">{r.supplierName}</span>,
    },
    {
      key: 'warehouse',
      header: 'Kho nhận',
      render: (r) => <span>{r.warehouseName}</span>,
    },
    {
      key: 'orderDate',
      header: 'Ngày đặt',
      render: (r) => <span className="tabular-nums">{formatDate(r.orderDate)}</span>,
    },
    {
      key: 'status',
      header: 'Trạng thái',
      render: (r) => <StatusBadge status={r.status} />,
    },
    {
      key: 'total',
      header: 'Tổng tiền',
      className: 'text-right tabular-nums',
      render: (r) => <span className="font-semibold">{formatCurrency(r.totalAmount)}</span>,
    },
  ]

  const salesColumns: DataTableColumn<SalesReportRow>[] = [
    {
      key: 'soNumber',
      header: 'Số SO',
      render: (r) => <span className="font-mono text-xs font-semibold">{r.soNumber}</span>,
    },
    {
      key: 'customer',
      header: 'Khách hàng',
      render: (r) => <span className="font-medium">{r.customerName}</span>,
    },
    {
      key: 'warehouse',
      header: 'Kho xuất',
      render: (r) => <span>{r.warehouseName}</span>,
    },
    {
      key: 'orderDate',
      header: 'Ngày đặt',
      render: (r) => <span className="tabular-nums">{formatDate(r.orderDate)}</span>,
    },
    {
      key: 'status',
      header: 'Trạng thái',
      render: (r) => <StatusBadge status={r.status} />,
    },
    {
      key: 'total',
      header: 'Tổng tiền',
      className: 'text-right tabular-nums',
      render: (r) => <span className="font-semibold">{formatCurrency(r.totalAmount)}</span>,
    },
  ]

  const supplierPerfColumns: DataTableColumn<SupplierPerformanceRow>[] = [
    {
      key: 'supplier',
      header: 'Nhà cung cấp',
      render: (r) => (
        <div>
          <p className="font-medium">{r.supplierName}</p>
          <p className="font-mono text-xs text-muted-foreground">{r.supplierCode}</p>
        </div>
      ),
    },
    {
      key: 'totalOrders',
      header: 'Tổng số đơn PO',
      className: 'text-right tabular-nums',
      render: (r) => <span className="font-medium">{formatNumber(r.totalOrders)}</span>,
    },
    {
      key: 'receivedOrders',
      header: 'Đơn đã hoàn tất nhận',
      className: 'text-right tabular-nums',
      render: (r) => <span className="font-medium text-success">{formatNumber(r.receivedOrders)}</span>,
    },
    {
      key: 'rate',
      header: 'Tỷ lệ hoàn tất',
      className: 'text-right tabular-nums',
      render: (r) => (
        <span>
          {r.totalOrders > 0 ? `${Math.round((r.receivedOrders / r.totalOrders) * 100)}%` : '0%'}
        </span>
      ),
    },
    {
      key: 'totalSpend',
      header: 'Tổng giá trị mua',
      className: 'text-right tabular-nums',
      render: (r) => <span className="font-semibold">{formatCurrency(r.totalSpend)}</span>,
    },
  ]

  return (
    <div className="space-y-6">
      <PageHeader
        title="Báo cáo vận hành"
        description="Theo dõi tồn kho, lịch sử biến động, đơn mua/bán, hiệu suất nhà cung cấp và xuất CSV chuẩn UTF-8."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" size="sm" onClick={resetFilters}>
              <RotateCcw className="size-4" />
              Đặt lại bộ lọc
            </Button>
            <PermissionGate permission={PERMISSIONS.REPORT_EXPORT}>
              <Button
                size="sm"
                onClick={handleExportExcel}
                disabled={dateRangeInvalid}
              >
                <FileSpreadsheet className="size-4" />
                Xuất Excel (.xls)
              </Button>
            </PermissionGate>
            {tab !== 'supplier-performance' && (
              <PermissionGate permission={PERMISSIONS.REPORT_EXPORT}>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={handleExportCsv}
                  disabled={isExporting || dateRangeInvalid}
                >
                  <Download className="size-4" />
                  {isExporting ? 'Đang xuất...' : 'Xuất CSV'}
                </Button>
              </PermissionGate>
            )}
          </div>
        }
      />

      <Card>
        <CardContent className="grid gap-3 pt-4 sm:grid-cols-2 lg:grid-cols-4">
          {tab !== 'supplier-performance' && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Kho</label>
              <select
                value={warehouseId}
                onChange={(e) => {
                  setWarehouseId(e.target.value)
                  setPage(0)
                }}
                className={`${selectClass} w-full`}
              >
                <option value="">Tất cả kho</option>
                {(warehousesQuery.data?.items ?? []).map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name} ({w.code})
                  </option>
                ))}
              </select>
            </div>
          )}

          {tab === 'inventory' && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Danh mục</label>
              <select
                value={categoryId}
                onChange={(e) => {
                  setCategoryId(e.target.value)
                  setPage(0)
                }}
                className={`${selectClass} w-full`}
              >
                <option value="">Tất cả danh mục</option>
                {(categoriesQuery.data?.items ?? []).map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          )}

          {(tab === 'inventory' || tab === 'movements') && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Sản phẩm</label>
              <select
                value={productId}
                onChange={(e) => {
                  setProductId(e.target.value)
                  setPage(0)
                }}
                className={`${selectClass} w-full`}
              >
                <option value="">Tất cả sản phẩm</option>
                {(productsQuery.data?.items ?? []).map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.sku} — {p.name}
                  </option>
                ))}
              </select>
            </div>
          )}

          {tab === 'movements' && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Loại biến động</label>
              <select
                value={movementType}
                onChange={(e) => {
                  setMovementType(e.target.value)
                  setPage(0)
                }}
                className={`${selectClass} w-full`}
              >
                <option value="">Tất cả loại</option>
                <option value="INBOUND_RECEIPT">Nhập kho (INBOUND_RECEIPT)</option>
                <option value="OUTBOUND_ISSUE">Xuất kho (OUTBOUND_ISSUE)</option>
                <option value="ADJUSTMENT_IN">Điều chỉnh tăng (ADJUSTMENT_IN)</option>
                <option value="ADJUSTMENT_OUT">Điều chỉnh giảm (ADJUSTMENT_OUT)</option>
                <option value="TRANSFER_OUT">Chuyển kho xuất (TRANSFER_OUT)</option>
                <option value="TRANSFER_IN">Chuyển kho nhập (TRANSFER_IN)</option>
              </select>
            </div>
          )}

          {tab === 'purchases' && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Nhà cung cấp</label>
              <select
                value={supplierId}
                onChange={(e) => {
                  setSupplierId(e.target.value)
                  setPage(0)
                }}
                className={`${selectClass} w-full`}
              >
                <option value="">Tất cả NCC</option>
                {(suppliersQuery.data?.items ?? []).map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name}
                  </option>
                ))}
              </select>
            </div>
          )}

          {tab === 'sales' && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Khách hàng</label>
              <select
                value={customerId}
                onChange={(e) => {
                  setCustomerId(e.target.value)
                  setPage(0)
                }}
                className={`${selectClass} w-full`}
              >
                <option value="">Tất cả khách hàng</option>
                {(customersQuery.data?.items ?? []).map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          )}

          {(tab === 'purchases' || tab === 'sales') && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Trạng thái đơn</label>
              <select
                value={orderStatus}
                onChange={(e) => {
                  setOrderStatus(e.target.value)
                  setPage(0)
                }}
                className={`${selectClass} w-full`}
              >
                <option value="">Tất cả trạng thái</option>
                <option value="DRAFT">DRAFT</option>
                <option value="PENDING">PENDING</option>
                <option value="APPROVED">APPROVED</option>
                <option value="REJECTED">REJECTED</option>
                {tab === 'purchases' ? (
                  <>
                    <option value="PARTIALLY_RECEIVED">PARTIALLY_RECEIVED</option>
                    <option value="RECEIVED">RECEIVED</option>
                  </>
                ) : (
                  <>
                    <option value="PROCESSING">PROCESSING</option>
                    <option value="SHIPPED">SHIPPED</option>
                    <option value="COMPLETED">COMPLETED</option>
                  </>
                )}
                <option value="CANCELLED">CANCELLED</option>
              </select>
            </div>
          )}

          {tab !== 'inventory' && (
            <>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">Từ ngày</label>
                <Input
                  type="date"
                  value={fromDate}
                  onChange={(e) => {
                    setFromDate(e.target.value)
                    setPage(0)
                  }}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">Đến ngày</label>
                <Input
                  type="date"
                  value={toDate}
                  onChange={(e) => {
                    setToDate(e.target.value)
                    setPage(0)
                  }}
                />
              </div>
            </>
          )}
        </CardContent>
        {dateRangeInvalid && (
          <p className="px-6 pb-4 text-xs text-destructive">
            Khoảng ngày không hợp lệ: Từ ngày phải nhỏ hơn hoặc bằng Đến ngày.
          </p>
        )}
      </Card>

      <Tabs value={tab} onValueChange={handleTabChange}>
        <TabsList className="flex-wrap">
          <TabsTrigger value="inventory">Tồn kho</TabsTrigger>
          <TabsTrigger value="movements">Biến động kho</TabsTrigger>
          <TabsTrigger value="purchases">Đơn mua hàng</TabsTrigger>
          <TabsTrigger value="sales">Đơn bán hàng</TabsTrigger>
          <TabsTrigger value="supplier-performance">Hiệu suất NCC</TabsTrigger>
        </TabsList>

        <TabsContent value="inventory" className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Dòng tồn kho</p>
                <p className="mt-1 font-heading text-xl font-bold tabular-nums">
                  {formatNumber(inventorySummary.totalRows)}
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Tổng SL thực tế</p>
                <p className="mt-1 font-heading text-xl font-bold tabular-nums">
                  {formatNumber(inventorySummary.totalOnHand)}
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Tổng giá trị tồn</p>
                <p className="mt-1 font-heading text-xl font-bold tabular-nums">
                  {formatCurrency(inventorySummary.totalValue)}
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Dưới tồn tối thiểu</p>
                <p className="mt-1 font-heading text-xl font-bold text-destructive tabular-nums">
                  {formatNumber(inventorySummary.lowStockCount)}
                </p>
              </CardContent>
            </Card>
          </div>

          <DataTable
            columns={inventoryColumns}
            rows={inventoryPage.slice}
            getRowId={(r) => `${r.warehouseId}-${r.productId}`}
            isLoading={inventoryQuery.isLoading}
            errorMessage={
              inventoryQuery.error ? normalizeApiError(inventoryQuery.error).message : null
            }
            onRetry={() => inventoryQuery.refetch()}
            page={inventoryPage.safePage}
            size={PAGE_SIZE}
            totalElements={inventoryPage.totalElements}
            totalPages={inventoryPage.totalPages}
            onPageChange={setPage}
          />
        </TabsContent>

        <TabsContent value="movements" className="space-y-4">
          <DataTable
            columns={movementColumns}
            rows={movementPage.slice}
            getRowId={(r) => r.movementCode}
            isLoading={movementQuery.isLoading}
            errorMessage={
              movementQuery.error ? normalizeApiError(movementQuery.error).message : null
            }
            onRetry={() => movementQuery.refetch()}
            page={movementPage.safePage}
            size={PAGE_SIZE}
            totalElements={movementPage.totalElements}
            totalPages={movementPage.totalPages}
            onPageChange={setPage}
          />
        </TabsContent>

        <TabsContent value="purchases" className="space-y-4">
          <DataTable
            columns={purchaseColumns}
            rows={purchasePage.slice}
            getRowId={(r) => r.id}
            isLoading={purchaseQuery.isLoading}
            errorMessage={
              purchaseQuery.error ? normalizeApiError(purchaseQuery.error).message : null
            }
            onRetry={() => purchaseQuery.refetch()}
            page={purchasePage.safePage}
            size={PAGE_SIZE}
            totalElements={purchasePage.totalElements}
            totalPages={purchasePage.totalPages}
            onPageChange={setPage}
          />
        </TabsContent>

        <TabsContent value="sales" className="space-y-4">
          <DataTable
            columns={salesColumns}
            rows={salesPage.slice}
            getRowId={(r) => r.id}
            isLoading={salesQuery.isLoading}
            errorMessage={
              salesQuery.error ? normalizeApiError(salesQuery.error).message : null
            }
            onRetry={() => salesQuery.refetch()}
            page={salesPage.safePage}
            size={PAGE_SIZE}
            totalElements={salesPage.totalElements}
            totalPages={salesPage.totalPages}
            onPageChange={setPage}
          />
        </TabsContent>

        <TabsContent value="supplier-performance" className="space-y-4">
          <DataTable
            columns={supplierPerfColumns}
            rows={supplierPerfPage.slice}
            getRowId={(r) => r.supplierId}
            isLoading={supplierPerfQuery.isLoading}
            errorMessage={
              supplierPerfQuery.error
                ? normalizeApiError(supplierPerfQuery.error).message
                : null
            }
            onRetry={() => supplierPerfQuery.refetch()}
            page={supplierPerfPage.safePage}
            size={PAGE_SIZE}
            totalElements={supplierPerfPage.totalElements}
            totalPages={supplierPerfPage.totalPages}
            onPageChange={setPage}
          />
        </TabsContent>
      </Tabs>
    </div>
  )
}
