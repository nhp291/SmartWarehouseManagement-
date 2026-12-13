import { useEffect, useState } from 'react'
import { Loader2, Search } from 'lucide-react'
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
import type { PermissionGroup, RoleItem } from '@/features/roles/api/roles.api'

interface RolePermissionsDialogProps {
  role: RoleItem | null
  permissionGroups: PermissionGroup[]
  onOpenChange: (open: boolean) => void
  loading?: boolean
  onSave: (roleId: number, permissionCodes: string[]) => Promise<void>
}

export function RolePermissionsDialog({
  role,
  permissionGroups,
  onOpenChange,
  loading = false,
  onSave,
}: RolePermissionsDialogProps) {
  const [selected, setSelected] = useState<string[]>([])
  const [search, setSearch] = useState('')

  useEffect(() => {
    if (role) {
      setSelected(role.permissions)
      setSearch('')
    }
  }, [role])

  const togglePermission = (code: string) => {
    setSelected((prev) =>
      prev.includes(code) ? prev.filter((item) => item !== code) : [...prev, code],
    )
  }

  const toggleGroup = (group: PermissionGroup) => {
    const groupCodes = group.permissions.map((p) => p.code)
    const allSelected = groupCodes.every((c) => selected.includes(c))
    if (allSelected) {
      setSelected((prev) => prev.filter((c) => !groupCodes.includes(c)))
    } else {
      setSelected((prev) => Array.from(new Set([...prev, ...groupCodes])))
    }
  }

  const normalized = search.trim().toLowerCase()
  const filteredGroups = permissionGroups
    .map((g) => ({
      ...g,
      permissions: g.permissions.filter(
        (p) =>
          !normalized ||
          p.code.toLowerCase().includes(normalized) ||
          p.description.toLowerCase().includes(normalized) ||
          g.resource.toLowerCase().includes(normalized),
      ),
    }))
    .filter((g) => g.permissions.length > 0)

  return (
    <Dialog open={Boolean(role)} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-3xl">
        <DialogHeader>
          <DialogTitle>Ma trận quyền RBAC: {role?.code}</DialogTitle>
          <DialogDescription>
            Đã chọn {selected.length} quyền. Các quyền quản trị lõi của vai trò ADMIN được bảo vệ bởi Backend.
          </DialogDescription>
        </DialogHeader>

        <div className="relative">
          <Search className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Lọc theo mã quyền hoặc nhóm tài nguyên..."
            className="pl-9"
          />
        </div>

        <div className="max-h-[55vh] space-y-3 overflow-y-auto pr-1">
          {filteredGroups.map((group) => {
            const allSelected = group.permissions.every((p) => selected.includes(p.code))
            return (
              <div key={group.resource} className="rounded-xl border bg-card p-3.5">
                <div className="mb-2.5 flex items-center justify-between border-b pb-2">
                  <span className="text-xs font-semibold tracking-wider text-foreground uppercase">
                    {group.resource} ({group.permissions.length})
                  </span>
                  <button
                    type="button"
                    onClick={() => toggleGroup(group)}
                    className="text-xs font-medium text-primary hover:underline"
                  >
                    {allSelected ? 'Bỏ chọn nhóm' : 'Chọn cả nhóm'}
                  </button>
                </div>

                <div className="grid gap-2 sm:grid-cols-2">
                  {group.permissions.map((perm) => (
                    <label
                      key={perm.code}
                      className="flex cursor-pointer items-start gap-2.5 rounded-lg p-1.5 transition-colors hover:bg-muted/50"
                    >
                      <input
                        type="checkbox"
                        checked={selected.includes(perm.code)}
                        onChange={() => togglePermission(perm.code)}
                        className="mt-0.5 size-4 shrink-0 accent-primary"
                      />
                      <div className="min-w-0 leading-tight">
                        <p className="font-mono text-xs font-medium text-foreground">
                          {perm.code}
                        </p>
                        <p className="mt-0.5 text-[11px] text-muted-foreground">
                          {perm.description}
                        </p>
                      </div>
                    </label>
                  ))}
                </div>
              </div>
            )
          })}
        </div>

        <DialogFooter>
          <Button variant="outline" disabled={loading} onClick={() => onOpenChange(false)}>
            Hủy
          </Button>
          <Button
            disabled={loading}
            onClick={async () => {
              if (role) await onSave(role.id, selected)
            }}
          >
            {loading && <Loader2 className="size-4 animate-spin" />}
            Lưu ma trận quyền
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
