import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { MoreHorizontal, Pencil, Plus, Power, Trash2 } from 'lucide-react'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn, type DataTableSort } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { Select } from '@/components/ui/select'
import { formatCurrency, formatNumber } from '@/design-system/tokens'
import {
  createProductApi,
  deleteProductApi,
  listCategoriesApi,
  listProductsApi,
  listUnitsApi,
  updateProductApi,
  updateProductStatusApi,
  type ProductItem,
  type RecordStatus,
} from '@/features/masterdata/api/masterdata.api'
import { ProductFormDialog } from '@/features/masterdata/components/ProductFormDialog'
import type { ProductFormValues } from '@/features/masterdata/schemas/masterdata.schemas'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function ProductsPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canUpdate = hasPermission(PERMISSIONS.PRODUCT_UPDATE)
  const canDelete = hasPermission(PERMISSIONS.PRODUCT_DELETE)
  const canReadCat = hasPermission(PERMISSIONS.CATEGORY_READ)
  const canReadUnit = hasPermission(PERMISSIONS.UNIT_READ)

  const [keyword, setKeyword] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [statusFilter, setStatusFilter] = useState<RecordStatus | ''>('')
  const [page, setPage] = useState(0)
  const [sort, setSort] = useState<DataTableSort>({ field: 'id', direction: 'asc' })

  const [formOpen, setFormOpen] = useState(false)
  const [editingProduct, setEditingProduct] = useState<ProductItem | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<ProductItem | null>(null)
  const [statusTarget, setStatusTarget] = useState<{
    product: ProductItem
    nextStatus: RecordStatus
  } | null>(null)

  const productsQuery = useQuery({
    queryKey: ['products', { keyword, categoryId, statusFilter, page, sort }],
    queryFn: () =>
      listProductsApi({
        keyword: keyword.trim() || undefined,
        categoryId: categoryId ? Number(categoryId) : undefined,
        status: statusFilter,
        page,
        size: 15,
        sort: `${sort.field},${sort.direction}`,
      }),
  })

  const categoriesQuery = useQuery({
    queryKey: ['categories', 'all'],
    queryFn: () => listCategoriesApi({ page: 0, size: 100 }),
    enabled: canReadCat,
  })

  const unitsQuery = useQuery({
    queryKey: ['units', 'all'],
    queryFn: () => listUnitsApi({ page: 0, size: 100 }),
    enabled: canReadUnit,
  })

  const createMutation = useMutation({
    mutationFn: createProductApi,
    onSuccess: () => {
      toast.success('Đã thêm sản phẩm mới')
      setFormOpen(false)
      void queryClient.invalidateQueries({ queryKey: ['products'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: Omit<ProductFormValues, 'sku'> }) =>
      updateProductApi(id, payload),
    onSuccess: () => {
      toast.success('Đã cập nhật sản phẩm')
      setFormOpen(false)
      setEditingProduct(null)
      void queryClient.invalidateQueries({ queryKey: ['products'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: RecordStatus }) =>
      updateProductStatusApi(id, status),
    onSuccess: (_, vars) => {
      toast.success(`Đã chuyển trạng thái sản phẩm sang ${vars.status}`)
      setStatusTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['products'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteMutation = useMutation({
    mutationFn: deleteProductApi,
    onSuccess: () => {
      toast.success('Đã xóa sản phẩm')
      setDeleteTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['products'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const handleSubmitForm = async (values: ProductFormValues) => {
    if (editingProduct) {
      await updateMutation.mutateAsync({
        id: editingProduct.id,
        payload: {
          name: values.name,
          description: values.description || undefined,
          imageUrl: values.imageUrl || undefined,
          categoryId: values.categoryId,
          unitId: values.unitId,
          purchasePrice: values.purchasePrice,
          sellingPrice: values.sellingPrice,
          minStockLevel: values.minStockLevel,
          trackExpiry: values.trackExpiry,
        },
      })
    } else {
      await createMutation.mutateAsync({
        ...values,
        sku: values.sku.toUpperCase(),
        description: values.description || undefined,
        imageUrl: values.imageUrl || undefined,
      })
    }
  }

  const columns: readonly DataTableColumn<ProductItem>[] = [
    {
      key: 'sku',
      header: 'SKU & Sản phẩm',
      sortable: true,
      render: (row) => (
        <div className="space-y-0.5">
          <p className="font-medium text-foreground">{row.name}</p>
          <div className="flex items-center gap-2">
            <span className="font-mono text-xs text-muted-foreground">{row.sku}</span>
            {row.trackExpiry && (
              <Badge variant="outline" className="text-[10px]">
                FEFO
              </Badge>
            )}
          </div>
        </div>
      ),
    },
    {
      key: 'categoryName',
      header: 'Danh mục / ĐVT',
      render: (row) => (
        <div className="text-xs">
          <p className="text-foreground">{row.categoryName ?? `#${row.categoryId}`}</p>
          <p className="text-muted-foreground">{row.unitCode ?? `#${row.unitId}`}</p>
        </div>
      ),
    },
    {
      key: 'purchasePrice',
      header: 'Giá nhập / Giá bán',
      sortable: true,
      render: (row) => (
        <div className="text-xs tabular-nums">
          <p className="text-muted-foreground">Nhập: {formatCurrency(row.purchasePrice)}</p>
          <p className="font-semibold text-foreground">Bán: {formatCurrency(row.sellingPrice)}</p>
        </div>
      ),
    },
    {
      key: 'minStockLevel',
      header: 'Tồn tối thiểu',
      sortable: true,
      render: (row) => (
        <span className="text-sm font-medium tabular-nums">
          {formatNumber(row.minStockLevel, 3)}
        </span>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      sortable: true,
      render: (row) => <StatusBadge status={row.status} />,
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right w-12',
      render: (row) =>
        canUpdate || canDelete ? (
          <DropdownMenu>
            <DropdownMenuTrigger
              aria-label={`Thao tác ${row.sku}`}
              className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
            >
              <MoreHorizontal className="size-4" />
            </DropdownMenuTrigger>
            <DropdownMenuContent>
              {canUpdate && (
                <DropdownMenuItem
                  onClick={() => {
                    setEditingProduct(row)
                    setFormOpen(true)
                  }}
                >
                  <Pencil className="size-4 text-muted-foreground" />
                  Chỉnh sửa
                </DropdownMenuItem>
              )}
              {canUpdate && (
                <DropdownMenuItem
                  onClick={() =>
                    setStatusTarget({
                      product: row,
                      nextStatus: row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
                    })
                  }
                >
                  <Power className="size-4 text-muted-foreground" />
                  {row.status === 'ACTIVE' ? 'Ngừng kinh doanh' : 'Kích hoạt lại'}
                </DropdownMenuItem>
              )}
              {canDelete && (
                <>
                  <DropdownMenuSeparator />
                  <DropdownMenuItem destructive onClick={() => setDeleteTarget(row)}>
                    <Trash2 className="size-4" />
                    Xóa sản phẩm
                  </DropdownMenuItem>
                </>
              )}
            </DropdownMenuContent>
          </DropdownMenu>
        ) : null,
    },
  ]

  const errObj = productsQuery.error ? normalizeApiError(productsQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý sản phẩm"
        description="Danh mục hàng hóa, mã SKU duy nhất, giá nhập/bán và định mức tồn kho tối thiểu."
        actions={
          <PermissionGate permission={PERMISSIONS.PRODUCT_CREATE}>
            <Button
              onClick={() => {
                setEditingProduct(null)
                setFormOpen(true)
              }}
            >
              <Plus className="size-4" />
              Thêm sản phẩm
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={productsQuery.data?.items ?? []}
        getRowId={(r) => r.id}
        isLoading={productsQuery.isLoading}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void productsQuery.refetch()}
        searchValue={keyword}
        onSearchChange={(val) => {
          setKeyword(val)
          setPage(0)
        }}
        searchPlaceholder="Tìm mã SKU hoặc tên sản phẩm..."
        filterSlot={
          <>
            {canReadCat && (
              <div className="w-44">
                <Select
                  aria-label="Lọc theo danh mục"
                  value={categoryId}
                  onChange={(e) => {
                    setCategoryId(e.target.value)
                    setPage(0)
                  }}
                >
                  <option value="">Tất cả danh mục</option>
                  {(categoriesQuery.data?.items ?? []).map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </Select>
              </div>
            )}
            <div className="w-40">
              <Select
                aria-label="Lọc trạng thái"
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as RecordStatus | '')
                  setPage(0)
                }}
              >
                <option value="">Tất cả trạng thái</option>
                <option value="ACTIVE">ACTIVE</option>
                <option value="INACTIVE">INACTIVE</option>
              </Select>
            </div>
          </>
        }
        sort={sort}
        onSortChange={(nextSort) => {
          setSort(nextSort)
          setPage(0)
        }}
        page={productsQuery.data?.page ?? page}
        size={productsQuery.data?.size ?? 15}
        totalElements={productsQuery.data?.totalElements ?? 0}
        totalPages={productsQuery.data?.totalPages ?? 1}
        onPageChange={setPage}
      />

      <ProductFormDialog
        open={formOpen}
        product={editingProduct}
        categories={categoriesQuery.data?.items ?? []}
        units={unitsQuery.data?.items ?? []}
        loading={createMutation.isPending || updateMutation.isPending}
        onOpenChange={(open) => {
          setFormOpen(open)
          if (!open) setEditingProduct(null)
        }}
        onSubmit={handleSubmitForm}
      />

      <ConfirmDialog
        open={Boolean(statusTarget)}
        onOpenChange={(open) => !open && setStatusTarget(null)}
        title={`Đổi trạng thái ${statusTarget?.product.sku}?`}
        description={`Sản phẩm sẽ được chuyển sang trạng thái ${statusTarget?.nextStatus}.`}
        confirmLabel="Xác nhận"
        destructive={statusTarget?.nextStatus === 'INACTIVE'}
        loading={statusMutation.isPending}
        onConfirm={() => {
          if (statusTarget) {
            statusMutation.mutate({
              id: statusTarget.product.id,
              status: statusTarget.nextStatus,
            })
          }
        }}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title={`Xóa sản phẩm ${deleteTarget?.sku}?`}
        description="Sản phẩm đã phát sinh tồn kho hoặc giao dịch sẽ không thể xóa (hệ thống yêu cầu chuyển sang INACTIVE)."
        confirmLabel="Xóa"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.id)
        }}
      />
    </div>
  )
}
