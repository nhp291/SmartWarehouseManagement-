import { FileQuestion } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'

export function NotFoundPage() {
  const navigate = useNavigate()

  return (
    <div className="flex min-h-[70vh] flex-col items-center justify-center px-6 text-center">
      <div className="mb-4 flex size-14 items-center justify-center rounded-2xl bg-muted text-muted-foreground">
        <FileQuestion className="size-7" />
      </div>
      <p className="font-mono text-xs font-semibold tracking-wider text-muted-foreground uppercase">
        404 · Not Found
      </p>
      <h1 className="mt-2 font-heading text-2xl font-semibold">
        Không tìm thấy trang yêu cầu
      </h1>
      <p className="mt-1.5 max-w-md text-sm text-muted-foreground">
        Đường dẫn không tồn tại hoặc đã được thay đổi trong hệ thống ISCMS.
      </p>
      <Button className="mt-6" onClick={() => navigate('/dashboard')}>
        Về Dashboard
      </Button>
    </div>
  )
}
