import { useState, type ChangeEvent } from 'react'
import { useMutation } from '@tanstack/react-query'
import { CheckCircle2, FileScan, Upload, AlertTriangle } from 'lucide-react'
import { toast } from 'sonner'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { formatNumber } from '@/design-system/tokens'
import { normalizeApiError } from '@/lib/axios'
import { verifyReceiptOcrApi, type ReceiptOcrResult } from '../api/ai.api'

export function ReceiptOcrPanel() {
  const [poNumber, setPoNumber] = useState('')
  const [rawText, setRawText] = useState('')
  const [imageBase64, setImageBase64] = useState<string | undefined>(undefined)
  const [mimeType, setMimeType] = useState('image/jpeg')
  const [fileName, setFileName] = useState<string | null>(null)
  const [result, setResult] = useState<ReceiptOcrResult | null>(null)

  const ocrMutation = useMutation({
    mutationFn: verifyReceiptOcrApi,
    onSuccess: (data) => {
      setResult(data)
      toast.success('Đã trích xuất và đối chiếu chứng từ nhập kho')
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const handleFileChange = (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0]
    if (!file) return
    setFileName(file.name)
    setMimeType(file.type || 'image/jpeg')
    const reader = new FileReader()
    reader.onload = () => {
      const dataUrl = String(reader.result || '')
      const commaIdx = dataUrl.indexOf(',')
      setImageBase64(commaIdx >= 0 ? dataUrl.slice(commaIdx + 1) : dataUrl)
    }
    reader.readAsDataURL(file)
  }

  const handleVerify = () => {
    if (!imageBase64 && !rawText.trim()) {
      toast.error('Vui lòng tải ảnh phiếu giao hàng hoặc dán nội dung văn bản chứng từ')
      return
    }
    ocrMutation.mutate({
      imageBase64,
      mimeType,
      rawText: rawText.trim() || undefined,
      poNumber: poNumber.trim() || undefined,
    })
  }

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base font-bold">
            <FileScan className="size-4 text-primary" />
            AI OCR & Đối chiếu chứng từ nhập kho với PO
          </CardTitle>
          <CardDescription>
            Tải ảnh phiếu giao hàng/hóa đơn NCC (dùng Vision LLM nếu đã cấu hình) hoặc dán danh sách mã hàng để tự động đối chiếu số lượng, số lô và hạn sử dụng với Đơn mua hàng (PO).
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <div className="space-y-1.5">
              <label className="text-xs font-semibold">Số Đơn mua hàng (PO Number — tùy chọn)</label>
              <Input
                placeholder="VD: PO-2026-0001"
                value={poNumber}
                onChange={(e) => setPoNumber(e.target.value)}
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-semibold">Tải ảnh phiếu giao hàng / hóa đơn</label>
              <label className="flex h-9 cursor-pointer items-center gap-2 rounded-lg border border-dashed border-input bg-muted/20 px-3 text-xs hover:bg-muted/40">
                <Upload className="size-4 text-muted-foreground" />
                <span className="truncate">{fileName || 'Chọn file ảnh (.jpg, .png, .webp)...'}</span>
                <input type="file" accept="image/*" onChange={handleFileChange} className="hidden" />
              </label>
            </div>
          </div>

          <div className="space-y-1.5">
            <label className="text-xs font-semibold">
              Hoặc dán nội dung phiếu giao hàng (mỗi dòng: SKU | Số lượng | Số lô | YYYY-MM-DD)
            </label>
            <textarea
              rows={4}
              value={rawText}
              onChange={(e) => setRawText(e.target.value)}
              placeholder={'SKU-001 | 50 | LOT-2026A | 2027-06-30\nSKU-002 | 20 | LOT-2026B | 2027-08-15'}
              className="w-full rounded-xl border border-input bg-background p-3 font-mono text-xs outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30"
            />
          </div>

          <Button onClick={handleVerify} disabled={ocrMutation.isPending} className="gap-1.5">
            <FileScan className="size-4" />
            {ocrMutation.isPending ? 'Đang trích xuất & đối chiếu...' : 'Quét chứng từ & Đối chiếu PO'}
          </Button>
        </CardContent>
      </Card>

      {result && (
        <Card>
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base font-bold">
                Kết quả đối chiếu {result.po_number ? `cho ${result.po_number}` : ''}
              </CardTitle>
              <CardDescription>
                {result.notes} · Phương thức: <span className="font-mono">{result.extraction_method}</span>
              </CardDescription>
            </div>
            <Badge variant={result.discrepancy_count > 0 ? 'destructive' : 'default'}>
              {result.discrepancy_count > 0 ? (
                <span className="flex items-center gap-1">
                  <AlertTriangle className="size-3" /> {result.discrepancy_count} sai lệch
                </span>
              ) : (
                <span className="flex items-center gap-1">
                  <CheckCircle2 className="size-3" /> Khớp 100%
                </span>
              )}
            </Badge>
          </CardHeader>
          <CardContent>
            {result.lines.length === 0 ? (
              <p className="py-6 text-center text-xs text-muted-foreground">
                Không trích xuất được dòng hàng hóa nào.
              </p>
            ) : (
              <div className="overflow-x-auto rounded-xl border">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b bg-muted/30 text-muted-foreground">
                      <th className="px-3 py-2">Trạng thái</th>
                      <th className="px-3 py-2">SKU</th>
                      <th className="px-3 py-2">Tên sản phẩm</th>
                      <th className="px-3 py-2 text-right">SL chứng từ</th>
                      <th className="px-3 py-2 text-right">SL còn lại PO</th>
                      <th className="px-3 py-2">Số lô</th>
                      <th className="px-3 py-2">Hạn sử dụng</th>
                    </tr>
                  </thead>
                  <tbody>
                    {result.lines.map((ln, idx) => (
                      <tr key={`${ln.sku}-${idx}`} className="border-b last:border-0">
                        <td className="px-3 py-2">
                          <Badge
                            variant={
                              ln.match_status === 'MATCHED'
                                ? 'default'
                                : ln.match_status === 'QUANTITY_MISMATCH'
                                  ? 'secondary'
                                  : 'destructive'
                            }
                            className="text-[10px]"
                          >
                            {ln.match_status}
                          </Badge>
                        </td>
                        <td className="px-3 py-2 font-mono font-semibold">{ln.sku}</td>
                        <td className="px-3 py-2">{ln.product_name || '—'}</td>
                        <td className="px-3 py-2 text-right font-semibold tabular-nums">
                          {formatNumber(ln.extracted_quantity)}
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {ln.expected_quantity != null ? formatNumber(ln.expected_quantity) : '—'}
                        </td>
                        <td className="px-3 py-2 font-mono">{ln.lot_number || '—'}</td>
                        <td className="px-3 py-2 tabular-nums">{ln.expiry_date || '—'}</td>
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
