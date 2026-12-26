import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { FolderTree, Loader2, Pencil, Plus, Ruler, Trash2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { cn } from 'cn'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import {
  createCategoryApi,
  createUnitApi,
  deleteCategoryApi,
  deleteUnitApi,
  listCategoriesApi,
  listUnitsApi,
  updateCategoryApi,
  updateUnitApi,
  type CategoryItem,
  type UnitItem,
} from '@/features/masterdata/api/masterdata.api'
import {
  categorySchema,
  unitSchema,
  type CategoryFormValues,
  type UnitFormValues,
} from '@/features/masterdata/schemas/masterdata.schemas'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function CategoriesPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canManageCat = hasPermission(PERMISSIONS.CATEGORY_MANAGE)
  const canReadUnit = hasPermission(PERMISSIONS.UNIT_READ)
  const canManageUnit = hasPermission(PERMISSIONS.UNIT_MANAGE)

  const [tab, setTab] = useState<'categories' | 'units'>('categories')
  const [catKeyword, setCatKeyword] = useState('')
  const debouncedCatKeyword = useDebouncedValue(catKeyword, 250)
  const [unitKeyword, setUnitKeyword] = useState('')
  const debouncedUnitKeyword = useDebouncedValue(unitKeyword, 250)

  const [catDialogOpen, setCatDialogOpen] = useState(false)
  const [editingCat, setEditingCat] = useState<CategoryItem | null>(null)
  const [deleteCat, setDeleteCat] = useState<CategoryItem | null>(null)

  const [unitDialogOpen, setUnitDialogOpen] = useState(false)
  const [editingUnit, setEditingUnit] = useState<UnitItem | null>(null)
  const [deleteUnit, setDeleteUnit] = useState<UnitItem | null>(null)

  const categoriesQuery = useInfiniteSearch({
    queryKey: ['categories', { keyword: debouncedCatKeyword.trim() }],
    queryFn: ({ page, size, signal }) =>
      listCategoriesApi({ keyword: debouncedCatKeyword.trim() || undefined, page, size }, signal),
  })

  const unitsQuery = useInfiniteSearch({
    queryKey: ['units', { keyword: debouncedUnitKeyword.trim() }],
    queryFn: ({ page, size, signal }) =>
      listUnitsApi({ keyword: debouncedUnitKeyword.trim() || undefined, page, size }, signal),
    enabled: canReadUnit,
  })

  const catForm = useForm<CategoryFormValues>({
    resolver: zodResolver(categorySchema),
    defaultValues: { code: '', name: '', description: '' },
  })

  const unitForm = useForm<UnitFormValues>({
    resolver: zodResolver(unitSchema),
    defaultValues: { code: '', name: '', description: '' },
  })

  useEffect(() => {
    if (catDialogOpen) {
      catForm.reset(
        editingCat
          ? { code: editingCat.code, name: editingCat.name, description: editingCat.description ?? '' }
          : { code: '', name: '', description: '' },
      )
    }
  }, [catDialogOpen, editingCat, catForm])

  useEffect(() => {
    if (unitDialogOpen) {
      unitForm.reset(
        editingUnit
          ? { code: editingUnit.code, name: editingUnit.name, description: editingUnit.description ?? '' }
          : { code: '', name: '', description: '' },
      )
    }
  }, [unitDialogOpen, editingUnit, unitForm])

  const saveCatMutation = useMutation({
    mutationFn: async (values: CategoryFormValues) => {
      if (editingCat) {
        return updateCategoryApi(editingCat.id, {
          name: values.name,
          description: values.description || undefined,
        })
      }
      return createCategoryApi({
        code: values.code.toUpperCase(),
        name: values.name,
        description: values.description || undefined,
      })
    },
    onSuccess: () => {
      toast.success(editingCat ? 'Đã cập nhật danh mục' : 'Đã tạo danh mục mới')
      setCatDialogOpen(false)
      setEditingCat(null)
      void queryClient.invalidateQueries({ queryKey: ['categories'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteCatMutation = useMutation({
    mutationFn: deleteCategoryApi,
    onSuccess: () => {
      toast.success('Đã xóa danh mục')
      setDeleteCat(null)
      void queryClient.invalidateQueries({ queryKey: ['categories'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const saveUnitMutation = useMutation({
    mutationFn: async (values: UnitFormValues) => {
      if (editingUnit) {
        return updateUnitApi(editingUnit.id, {
          name: values.name,
          description: values.description || undefined,
        })
      }
      return createUnitApi({
        code: values.code.toUpperCase(),
        name: values.name,
        description: values.description || undefined,
      })
    },
    onSuccess: () => {
      toast.success(editingUnit ? 'Đã cập nhật đơn vị tính' : 'Đã tạo đơn vị tính mới')
      setUnitDialogOpen(false)
      setEditingUnit(null)
      void queryClient.invalidateQueries({ queryKey: ['units'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteUnitMutation = useMutation({
    mutationFn: deleteUnitApi,
    onSuccess: () => {
      toast.success('Đã xóa đơn vị tính')
      setDeleteUnit(null)
      void queryClient.invalidateQueries({ queryKey: ['units'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const categoryColumns: readonly DataTableColumn<CategoryItem>[] = [
    {
      key: 'code',
      header: 'Mã & Tên danh mục',
      render: (row) => (
        <div>
          <p className="font-medium text-foreground">{row.name}</p>
          <p className="font-mono text-xs text-muted-foreground">{row.code}</p>
        </div>
      ),
    },
    {
      key: 'description',
      header: 'Mô tả',
      render: (row) => (
        <span className="text-xs text-muted-foreground">{row.description ?? '—'}</span>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      render: (row) => <StatusBadge status={row.status} />,
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (row) =>
        canManageCat ? (
          <div className="flex justify-end gap-1">
            <Button
              variant="ghost"
              size="icon-xs"
              aria-label={`Sửa ${row.code}`}
              onClick={() => {
                setEditingCat(row)
                setCatDialogOpen(true)
              }}
            >
              <Pencil className="size-3.5" />
            </Button>
            <Button
              variant="ghost"
              size="icon-xs"
              aria-label={`Xóa ${row.code}`}
              onClick={() => setDeleteCat(row)}
            >
              <Trash2 className="size-3.5 text-destructive" />
            </Button>
          </div>
        ) : null,
    },
  ]

  const unitColumns: readonly DataTableColumn<UnitItem>[] = [
    {
      key: 'code',
      header: 'Mã & Tên ĐVT',
      render: (row) => (
        <div>
          <p className="font-medium text-foreground">{row.name}</p>
          <p className="font-mono text-xs text-muted-foreground">{row.code}</p>
        </div>
      ),
    },
    {
      key: 'description',
      header: 'Mô tả',
      render: (row) => (
        <span className="text-xs text-muted-foreground">{row.description ?? '—'}</span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (row) =>
        canManageUnit ? (
          <div className="flex justify-end gap-1">
            <Button
              variant="ghost"
              size="icon-xs"
              aria-label={`Sửa ${row.code}`}
              onClick={() => {
                setEditingUnit(row)
                setUnitDialogOpen(true)
              }}
            >
              <Pencil className="size-3.5" />
            </Button>
            <Button
              variant="ghost"
              size="icon-xs"
              aria-label={`Xóa ${row.code}`}
              onClick={() => setDeleteUnit(row)}
            >
              <Trash2 className="size-3.5 text-destructive" />
            </Button>
          </div>
        ) : null,
    },
  ]

  const activeError =
    tab === 'categories'
      ? categoriesQuery.error
        ? normalizeApiError(categoriesQuery.error)
        : null
      : unitsQuery.error
        ? normalizeApiError(unitsQuery.error)
        : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Danh mục & Đơn vị tính"
        description="Quản lý phân loại sản phẩm và đơn vị đo lường; tự động chặn xóa khi đang được sản phẩm tham chiếu."
        actions={
          <div className="flex items-center gap-2">
            {canReadUnit && (
              <div className="inline-flex rounded-lg border bg-card p-0.5">
                <button
                  type="button"
                  onClick={() => setTab('categories')}
                  className={cn(
                    'inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium',
                    tab === 'categories'
                      ? 'bg-primary text-primary-foreground'
                      : 'text-muted-foreground hover:text-foreground',
                  )}
                >
                  <FolderTree className="size-3.5" />
                  Danh mục
                </button>
                <button
                  type="button"
                  onClick={() => setTab('units')}
                  className={cn(
                    'inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium',
                    tab === 'units'
                      ? 'bg-primary text-primary-foreground'
                      : 'text-muted-foreground hover:text-foreground',
                  )}
                >
                  <Ruler className="size-3.5" />
                  Đơn vị tính
                </button>
              </div>
            )}

            {tab === 'categories' && canManageCat && (
              <Button
                onClick={() => {
                  setEditingCat(null)
                  setCatDialogOpen(true)
                }}
              >
                <Plus className="size-4" />
                Thêm danh mục
              </Button>
            )}
            {tab === 'units' && canManageUnit && (
              <Button
                onClick={() => {
                  setEditingUnit(null)
                  setUnitDialogOpen(true)
                }}
              >
                <Plus className="size-4" />
                Thêm ĐVT
              </Button>
            )}
          </div>
        }
      />

      {tab === 'categories' ? (
        <DataTable
          columns={categoryColumns}
          rows={categoriesQuery.items}
          getRowId={(r) => r.id}
          isLoading={categoriesQuery.isLoading}
          isFetching={categoriesQuery.isFetching}
          errorMessage={activeError?.message}
          errorCode={activeError?.code}
          onRetry={() => void categoriesQuery.refetch()}
          searchValue={catKeyword}
          onSearchChange={setCatKeyword}
          searchPlaceholder="Tìm mã hoặc tên danh mục..."
          totalElements={categoriesQuery.totalElements}
          hasNextPage={categoriesQuery.hasNextPage}
          isFetchingNextPage={categoriesQuery.isFetchingNextPage}
          onLoadMore={() => void categoriesQuery.fetchNextPage()}
        />
      ) : (
        <DataTable
          columns={unitColumns}
          rows={unitsQuery.items}
          getRowId={(r) => r.id}
          isLoading={unitsQuery.isLoading}
          isFetching={unitsQuery.isFetching}
          errorMessage={activeError?.message}
          errorCode={activeError?.code}
          onRetry={() => void unitsQuery.refetch()}
          searchValue={unitKeyword}
          onSearchChange={setUnitKeyword}
          searchPlaceholder="Tìm mã hoặc tên đơn vị..."
          totalElements={unitsQuery.totalElements}
          hasNextPage={unitsQuery.hasNextPage}
          isFetchingNextPage={unitsQuery.isFetchingNextPage}
          onLoadMore={() => void unitsQuery.fetchNextPage()}
        />
      )}

      <Dialog open={catDialogOpen} onOpenChange={setCatDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {editingCat ? `Sửa danh mục ${editingCat.code}` : 'Thêm danh mục mới'}
            </DialogTitle>
            <DialogDescription>Mã danh mục viết in hoa (ví dụ: ELEC, PACK).</DialogDescription>
          </DialogHeader>
          <form
            onSubmit={catForm.handleSubmit(async (v) => {
              await saveCatMutation.mutateAsync(v)
            })}
            className="space-y-4"
            noValidate
          >
            <div className="space-y-1.5">
              <Label htmlFor="cat-code">Mã danh mục</Label>
              <Input id="cat-code" disabled={Boolean(editingCat)} {...catForm.register('code')} />
              {catForm.formState.errors.code && (
                <p className="text-xs text-destructive">{catForm.formState.errors.code.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="cat-name">Tên danh mục</Label>
              <Input id="cat-name" {...catForm.register('name')} />
              {catForm.formState.errors.name && (
                <p className="text-xs text-destructive">{catForm.formState.errors.name.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="cat-desc">Mô tả</Label>
              <Textarea id="cat-desc" {...catForm.register('description')} />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCatDialogOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={saveCatMutation.isPending}>
                {saveCatMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Lưu
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={unitDialogOpen} onOpenChange={setUnitDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {editingUnit ? `Sửa đơn vị ${editingUnit.code}` : 'Thêm đơn vị tính'}
            </DialogTitle>
            <DialogDescription>Mã đơn vị tính viết in hoa (ví dụ: PCS, KG, BOX).</DialogDescription>
          </DialogHeader>
          <form
            onSubmit={unitForm.handleSubmit(async (v) => {
              await saveUnitMutation.mutateAsync(v)
            })}
            className="space-y-4"
            noValidate
          >
            <div className="space-y-1.5">
              <Label htmlFor="unit-code">Mã đơn vị</Label>
              <Input id="unit-code" disabled={Boolean(editingUnit)} {...unitForm.register('code')} />
              {unitForm.formState.errors.code && (
                <p className="text-xs text-destructive">{unitForm.formState.errors.code.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="unit-name">Tên đơn vị</Label>
              <Input id="unit-name" {...unitForm.register('name')} />
              {unitForm.formState.errors.name && (
                <p className="text-xs text-destructive">{unitForm.formState.errors.name.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="unit-desc">Mô tả</Label>
              <Textarea id="unit-desc" {...unitForm.register('description')} />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setUnitDialogOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={saveUnitMutation.isPending}>
                {saveUnitMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Lưu
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleteCat)}
        onOpenChange={(open) => !open && setDeleteCat(null)}
        title={`Xóa danh mục ${deleteCat?.code}?`}
        description="Danh mục đang có sản phẩm sử dụng sẽ bị Backend từ chối xóa."
        confirmLabel="Xóa"
        destructive
        loading={deleteCatMutation.isPending}
        onConfirm={() => {
          if (deleteCat) deleteCatMutation.mutate(deleteCat.id)
        }}
      />

      <ConfirmDialog
        open={Boolean(deleteUnit)}
        onOpenChange={(open) => !open && setDeleteUnit(null)}
        title={`Xóa đơn vị ${deleteUnit?.code}?`}
        description="Đơn vị tính đang được sản phẩm tham chiếu sẽ bị từ chối xóa."
        confirmLabel="Xóa"
        destructive
        loading={deleteUnitMutation.isPending}
        onConfirm={() => {
          if (deleteUnit) deleteUnitMutation.mutate(deleteUnit.id)
        }}
      />
    </div>
  )
}
