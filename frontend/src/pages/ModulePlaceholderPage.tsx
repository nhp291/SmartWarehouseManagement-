import { Construction } from 'lucide-react'
import { PageHeader } from '@/components/common/PageHeader'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'

interface ModulePlaceholderPageProps {
  title: string
  description: string
  endpointHint: string
}

export function ModulePlaceholderPage({
  title,
  description,
  endpointHint,
}: ModulePlaceholderPageProps) {
  return (
    <div className="space-y-6">
      <PageHeader title={title} description={description} />
      <Card>
        <CardHeader>
          <div className="flex items-center gap-2.5">
            <div className="flex size-9 items-center justify-center rounded-lg bg-primary/10 text-primary">
              <Construction className="size-4" />
            </div>
            <div>
              <CardTitle>Module đã sẵn sàng kết nối API</CardTitle>
              <CardDescription>
                Routing, bảo vệ quyền RBAC và layout đã hoàn thiện cho phân hệ này.
              </CardDescription>
            </div>
          </div>
        </CardHeader>
        <CardContent>
          <p className="text-xs text-muted-foreground">
            Backend endpoint:{' '}
            <code className="rounded bg-muted px-1.5 py-0.5 font-mono text-foreground">
              {endpointHint}
            </code>
          </p>
        </CardContent>
      </Card>
    </div>
  )
}
