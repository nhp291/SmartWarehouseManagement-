import {
  ArrowLeftRight,
  BarChart3,
  Bell,
  Boxes,
  Building2,
  ClipboardCheck,
  FileCheck2,
  FolderTree,
  LayoutDashboard,
  Package,
  PackageCheck,
  PackageMinus,
  Settings,
  ShieldCheck,
  ShoppingCart,
  SlidersHorizontal,
  Sparkles,
  Truck,
  UserCheck,
  Users,
  Warehouse,
  type LucideIcon,
} from 'lucide-react'
import { PERMISSIONS } from '@/lib/permissions'

export interface NavItem {
  label: string
  path: string
  icon: LucideIcon
  permissions?: readonly string[]
}

export interface NavGroup {
  title: string
  items: readonly NavItem[]
}

export const NAV_GROUPS: readonly NavGroup[] = [
  {
    title: 'Tổng quan',
    items: [
      {
        label: 'Dashboard',
        path: '/dashboard',
        icon: LayoutDashboard,
      },
      {
        label: 'Thông báo',
        path: '/notifications',
        icon: Bell,
        permissions: [PERMISSIONS.NOTIFICATION_READ],
      },
    ],
  },
  {
    title: 'Mua hàng & Nhập kho',
    items: [
      {
        label: 'Đơn mua hàng',
        path: '/purchases',
        icon: ShoppingCart,
        permissions: [PERMISSIONS.PURCHASE_READ],
      },
      {
        label: 'Phiếu nhập kho',
        path: '/receipts',
        icon: PackageCheck,
        permissions: [PERMISSIONS.RECEIPT_READ],
      },
      {
        label: 'Nhà cung cấp',
        path: '/suppliers',
        icon: Building2,
        permissions: [PERMISSIONS.SUPPLIER_READ],
      },
    ],
  },
  {
    title: 'Bán hàng & Xuất kho',
    items: [
      {
        label: 'Đơn bán hàng',
        path: '/sales',
        icon: FileCheck2,
        permissions: [PERMISSIONS.SALES_READ],
      },
      {
        label: 'Phiếu xuất kho',
        path: '/issues',
        icon: PackageMinus,
        permissions: [PERMISSIONS.ISSUE_READ],
      },
      {
        label: 'Khách hàng',
        path: '/customers',
        icon: UserCheck,
        permissions: [PERMISSIONS.CUSTOMER_READ],
      },
    ],
  },
  {
    title: 'Kho & Tồn kho',
    items: [
      {
        label: 'Kho hàng',
        path: '/warehouses',
        icon: Warehouse,
        permissions: [PERMISSIONS.WAREHOUSE_READ],
      },
      {
        label: 'Tồn kho',
        path: '/inventory',
        icon: Boxes,
        permissions: [PERMISSIONS.INVENTORY_READ],
      },
      {
        label: 'Kiểm kê',
        path: '/stocktakes',
        icon: ClipboardCheck,
        permissions: [PERMISSIONS.STOCKTAKE_READ],
      },
      {
        label: 'Điều chỉnh kho',
        path: '/adjustments',
        icon: SlidersHorizontal,
        permissions: [PERMISSIONS.ADJUSTMENT_READ],
      },
      {
        label: 'Điều chuyển kho',
        path: '/transfers',
        icon: ArrowLeftRight,
        permissions: [PERMISSIONS.TRANSFER_READ],
      },
    ],
  },
  {
    title: 'Danh mục hàng hóa',
    items: [
      {
        label: 'Sản phẩm',
        path: '/products',
        icon: Package,
        permissions: [PERMISSIONS.PRODUCT_READ],
      },
      {
        label: 'Danh mục',
        path: '/categories',
        icon: FolderTree,
        permissions: [PERMISSIONS.CATEGORY_READ],
      },
    ],
  },
  {
    title: 'Báo cáo & AI',
    items: [
      {
        label: 'Báo cáo',
        path: '/reports',
        icon: BarChart3,
        permissions: [PERMISSIONS.REPORT_READ],
      },
      {
        label: 'AI Analytics',
        path: '/ai',
        icon: Sparkles,
        permissions: [
          PERMISSIONS.AI_FORECAST_READ,
          PERMISSIONS.AI_REORDER_READ,
          PERMISSIONS.AI_ANOMALY_READ,
          PERMISSIONS.AI_ASSISTANT_ASK,
        ],
      },
    ],
  },
  {
    title: 'Quản trị',
    items: [
      {
        label: 'Người dùng',
        path: '/users',
        icon: Users,
        permissions: [PERMISSIONS.USER_READ],
      },
      {
        label: 'Vai trò & Quyền',
        path: '/roles',
        icon: ShieldCheck,
        permissions: [PERMISSIONS.ROLE_READ],
      },
      {
        label: 'Hồ sơ & Cài đặt',
        path: '/profile',
        icon: Settings,
      },
    ],
  },
]

export const BRAND_ICON = Truck

export const ROUTE_LABELS: Record<string, string> = {
  dashboard: 'Dashboard',
  notifications: 'Thông báo',
  purchases: 'Đơn mua hàng',
  receipts: 'Phiếu nhập kho',
  suppliers: 'Nhà cung cấp',
  sales: 'Đơn bán hàng',
  issues: 'Phiếu xuất kho',
  customers: 'Khách hàng',
  warehouses: 'Kho hàng',
  inventory: 'Tồn kho',
  stocktakes: 'Kiểm kê kho',
  adjustments: 'Điều chỉnh tồn kho',
  transfers: 'Điều chuyển kho',
  products: 'Sản phẩm',
  categories: 'Danh mục',
  reports: 'Báo cáo',
  ai: 'AI Analytics',
  users: 'Quản lý người dùng',
  roles: 'Vai trò & Phân quyền',
  profile: 'Hồ sơ & Cài đặt',
}
