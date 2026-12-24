import { ShieldAlert } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'

export function ForbiddenPage() {
  const navigate = useNavigate()

  return (
    <div className="flex min-h-[70vh] flex-col items-center justify-center px-6 text-center">
      <div className="mb-4 flex size-14 items-center justify-center rounded-2xl bg-destructive/10 text-destructive">
        <ShieldAlert className="size-7" />
      </div>
      <p className="font-mono text-xs font-semibold tracking-wider text-muted-foreground uppercase">
        403 · ERR_FORBIDDEN
      </p>
      <h1 className="mt-2 font-heading text-2xl font-semibold">
        Không có quyền truy cập chức năng này
      </h1>
      <p className="mt-1.5 max-w-md text-sm text-muted-foreground">
        Tài khoản hiện tại không có quyền RBAC phù hợp cho màn hình này. Liên hệ quản trị viên nếu bạn cần được cấp quyền.
      </p>
      <div className="mt-6 flex items-center gap-2">
        <Button variant="outline" onClick={() => navigate(-1)}>
          Quay lại
        </Button>
        <Button onClick={() => navigate('/dashboard')}>Về Dashboard</Button>
      </div>
    </div>
  )
}
