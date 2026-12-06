USE SmartWarehouseManagement;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- Seed script is intended for a fresh schema. It uses explicit IDs.
INSERT INTO users
(id, username, email, password_hash, full_name, phone, status, password_changed_at)
VALUES
(1,'admin','admin@iscms.local','{BCRYPT_HASH_FOR_Admin@123}','System Administrator','0900000001','ACTIVE',NOW()),
(2,'manager','manager@iscms.local','{BCRYPT_HASH_FOR_Admin@123}','Nguyen Minh Quan','0900000002','ACTIVE',NOW()),
(3,'wh.manager','warehouse.manager@iscms.local','{BCRYPT_HASH_FOR_Admin@123}','Tran Duc Long','0900000003','ACTIVE',NOW()),
(4,'wh.staff','warehouse.staff@iscms.local','{BCRYPT_HASH_FOR_Admin@123}','Le Hoang Nam','0900000004','ACTIVE',NOW()),
(5,'purchasing','purchasing@iscms.local','{BCRYPT_HASH_FOR_Admin@123}','Pham Thu Ha','0900000005','ACTIVE',NOW()),
(6,'sales','sales@iscms.local','{BCRYPT_HASH_FOR_Admin@123}','Vo Thanh Dat','0900000006','ACTIVE',NOW()),
(7,'inventory','inventory@iscms.local','{BCRYPT_HASH_FOR_Admin@123}','Do Ngoc Anh','0900000007','ACTIVE',NOW());

INSERT INTO roles(id,role_code,role_name,description) VALUES
(1,'ADMIN','Quản trị hệ thống','Quản lý tài khoản, vai trò, cấu hình và toàn hệ thống'),
(2,'MANAGER','Quản lý doanh nghiệp','Theo dõi và phê duyệt nghiệp vụ'),
(3,'WAREHOUSE_MANAGER','Quản lý kho','Quản lý kho và xác nhận giao dịch vật lý'),
(4,'WAREHOUSE_STAFF','Nhân viên kho','Thực hiện nhận, chuẩn bị và kiểm đếm hàng'),
(5,'PURCHASING_STAFF','Nhân viên mua hàng','Quản lý nhà cung cấp và đơn mua hàng'),
(6,'SALES_STAFF','Nhân viên bán hàng','Quản lý khách hàng và đơn bán hàng'),
(7,'INVENTORY_CLERK','Nhân viên kiểm kê','Theo dõi và kiểm kê tồn kho');

INSERT INTO permissions(permission_code,permission_name,module,description) VALUES
('DASHBOARD_VIEW','Xem dashboard','DASHBOARD','Xem số liệu tổng quan'),
('USER_VIEW','Xem người dùng','USER','Xem danh sách tài khoản'),
('USER_CREATE','Tạo người dùng','USER','Tạo tài khoản'),
('USER_UPDATE','Sửa người dùng','USER','Cập nhật tài khoản'),
('USER_LOCK','Khóa người dùng','USER','Khóa hoặc mở khóa tài khoản'),
('ROLE_VIEW','Xem vai trò','ROLE','Xem role và permission'),
('ROLE_MANAGE','Quản lý vai trò','ROLE','Tạo sửa role và gán permission'),
('PRODUCT_VIEW','Xem sản phẩm','PRODUCT','Xem danh mục sản phẩm'),
('PRODUCT_CREATE','Tạo sản phẩm','PRODUCT','Tạo sản phẩm'),
('PRODUCT_UPDATE','Sửa sản phẩm','PRODUCT','Cập nhật sản phẩm'),
('PRODUCT_DELETE','Ngừng sản phẩm','PRODUCT','Ngừng kinh doanh sản phẩm'),
('CATEGORY_MANAGE','Quản lý danh mục','CATEGORY','CRUD danh mục'),
('SUPPLIER_VIEW','Xem nhà cung cấp','SUPPLIER','Xem nhà cung cấp'),
('SUPPLIER_MANAGE','Quản lý nhà cung cấp','SUPPLIER','CRUD nhà cung cấp'),
('CUSTOMER_VIEW','Xem khách hàng','CUSTOMER','Xem dữ liệu khách hàng'),
('CUSTOMER_MANAGE','Quản lý khách hàng','CUSTOMER','CRUD khách hàng'),
('WAREHOUSE_VIEW','Xem kho','WAREHOUSE','Xem thông tin kho'),
('WAREHOUSE_MANAGE','Quản lý kho','WAREHOUSE','CRUD kho và vị trí'),
('INVENTORY_VIEW','Xem tồn kho','INVENTORY','Xem tồn kho'),
('INVENTORY_COUNT','Kiểm kê','INVENTORY','Ghi nhận kiểm kê'),
('INVENTORY_ADJUST_REQUEST','Yêu cầu điều chỉnh','INVENTORY','Tạo yêu cầu điều chỉnh'),
('INVENTORY_ADJUST_APPROVE','Duyệt điều chỉnh','INVENTORY','Phê duyệt điều chỉnh'),
('PURCHASE_VIEW','Xem đơn mua','PURCHASE','Xem đơn mua hàng'),
('PURCHASE_CREATE','Tạo đơn mua','PURCHASE','Tạo đơn mua hàng'),
('PURCHASE_APPROVE','Duyệt đơn mua','PURCHASE','Phê duyệt đơn mua'),
('RECEIPT_CREATE','Lập phiếu nhập','RECEIPT','Ghi nhận hàng thực nhận'),
('RECEIPT_CONFIRM','Xác nhận nhập','RECEIPT','Xác nhận nhập kho'),
('SALES_VIEW','Xem đơn bán','SALES','Xem đơn bán hàng'),
('SALES_CREATE','Tạo đơn bán','SALES','Tạo đơn bán hàng'),
('SALES_APPROVE','Duyệt đơn bán','SALES','Phê duyệt đơn bán'),
('ISSUE_CREATE','Lập phiếu xuất','ISSUE','Chuẩn bị phiếu xuất'),
('ISSUE_CONFIRM','Xác nhận xuất','ISSUE','Xác nhận xuất kho'),
('REPORT_VIEW','Xem báo cáo','REPORT','Xem báo cáo'),
('REPORT_EXPORT','Xuất báo cáo','REPORT','Xuất Excel/PDF'),
('AI_ANALYZE','Phân tích AI','AI','Truy cập phân tích AI'),
('AI_FORECAST','Dự báo AI','AI','Dự báo nhu cầu'),
('AUDIT_VIEW','Xem audit log','AUDIT','Xem lịch sử thao tác');

INSERT INTO user_roles(user_id,role_id,assigned_by) VALUES
(1,1,1),(2,2,1),(3,3,1),(4,4,1),(5,5,1),(6,6,1),(7,7,1);

-- Permission assignment: explicit role mapping for demo.
-- ADMIN gets all permissions.
INSERT INTO role_permissions(role_id,permission_id)
SELECT 1,id FROM permissions;

-- MANAGER
INSERT INTO role_permissions(role_id,permission_id)
SELECT 2,id FROM permissions
WHERE permission_code IN ('DASHBOARD_VIEW','USER_VIEW','PRODUCT_VIEW','CATEGORY_MANAGE',
'SUPPLIER_VIEW','CUSTOMER_VIEW','WAREHOUSE_VIEW','INVENTORY_VIEW','PURCHASE_VIEW',
'PURCHASE_APPROVE','SALES_VIEW','SALES_APPROVE','REPORT_VIEW','REPORT_EXPORT','AI_ANALYZE',
'AI_FORECAST','AUDIT_VIEW','INVENTORY_ADJUST_APPROVE');

-- WAREHOUSE_MANAGER
INSERT INTO role_permissions(role_id,permission_id)
SELECT 3,id FROM permissions
WHERE permission_code IN ('DASHBOARD_VIEW','PRODUCT_VIEW','SUPPLIER_VIEW','WAREHOUSE_VIEW',
'WAREHOUSE_MANAGE','INVENTORY_VIEW','INVENTORY_COUNT','INVENTORY_ADJUST_REQUEST',
'INVENTORY_ADJUST_APPROVE','PURCHASE_VIEW','RECEIPT_CREATE','RECEIPT_CONFIRM',
'SALES_VIEW','ISSUE_CREATE','ISSUE_CONFIRM','REPORT_VIEW','AI_ANALYZE','AI_FORECAST');

-- WAREHOUSE_STAFF
INSERT INTO role_permissions(role_id,permission_id)
SELECT 4,id FROM permissions
WHERE permission_code IN ('DASHBOARD_VIEW','PRODUCT_VIEW','WAREHOUSE_VIEW','INVENTORY_VIEW',
'INVENTORY_COUNT','INVENTORY_ADJUST_REQUEST','PURCHASE_VIEW','RECEIPT_CREATE',
'SALES_VIEW','ISSUE_CREATE');

-- PURCHASING_STAFF
INSERT INTO role_permissions(role_id,permission_id)
SELECT 5,id FROM permissions
WHERE permission_code IN ('DASHBOARD_VIEW','PRODUCT_VIEW','SUPPLIER_VIEW','SUPPLIER_MANAGE',
'WAREHOUSE_VIEW','INVENTORY_VIEW','PURCHASE_VIEW','PURCHASE_CREATE','REPORT_VIEW','AI_ANALYZE');

-- SALES_STAFF
INSERT INTO role_permissions(role_id,permission_id)
SELECT 6,id FROM permissions
WHERE permission_code IN ('DASHBOARD_VIEW','PRODUCT_VIEW','CUSTOMER_VIEW','CUSTOMER_MANAGE',
'WAREHOUSE_VIEW','INVENTORY_VIEW','SALES_VIEW','SALES_CREATE','REPORT_VIEW','AI_ANALYZE');

-- INVENTORY_CLERK
INSERT INTO role_permissions(role_id,permission_id)
SELECT 7,id FROM permissions
WHERE permission_code IN ('DASHBOARD_VIEW','PRODUCT_VIEW','WAREHOUSE_VIEW','INVENTORY_VIEW',
'INVENTORY_COUNT','INVENTORY_ADJUST_REQUEST','REPORT_VIEW','AI_ANALYZE','AI_FORECAST');

INSERT INTO units(id,unit_code,unit_name,description) VALUES
(1,'PCS','Cái','Đơn vị sản phẩm'),
(2,'BOX','Hộp','Đơn vị đóng hộp'),
(3,'REAM','Ram','Giấy in'),
(4,'SET','Bộ','Bộ sản phẩm'),
(5,'KG','Kilogram','Đơn vị khối lượng');

INSERT INTO categories(id,category_code,category_name,description) VALUES
(1,'CAT-ELEC','Thiết bị điện tử','Thiết bị và phụ kiện điện tử'),
(2,'CAT-OFFICE','Văn phòng phẩm','Vật tư văn phòng'),
(3,'CAT-ACCESS','Phụ kiện máy tính','Phụ kiện và thiết bị ngoại vi'),
(4,'CAT-NET','Thiết bị mạng','Thiết bị mạng và kết nối');

INSERT INTO suppliers(id,supplier_code,supplier_name,tax_code,contact_person,phone,email,address,payment_terms,status) VALUES
(1,'SUP-001','Công ty TNHH Công nghệ Sao Việt','0312345678','Nguyễn Hải Yến','02873000001','sales@saoviet.example','Quận 10, TP. Hồ Chí Minh','Thanh toán 30 ngày','ACTIVE'),
(2,'SUP-002','Công ty CP Thiết bị Minh Phát','0312345679','Trần Quốc Bảo','02873000002','contact@minhphat.example','Thủ Đức, TP. Hồ Chí Minh','Thanh toán 15 ngày','ACTIVE'),
(3,'SUP-003','Công ty TNHH Văn phòng phẩm An Phú','0312345680','Lê Thu Trang','02873000003','order@anphu.example','Bình Tân, TP. Hồ Chí Minh','Thanh toán ngay','ACTIVE'),
(4,'SUP-004','Công ty Thiết bị Mạng Đại Nam','0312345681','Phạm Minh Đức','02873000004','support@dainam.example','Tân Bình, TP. Hồ Chí Minh','Thanh toán 30 ngày','ACTIVE');

INSERT INTO customers(id,customer_code,customer_name,customer_type,tax_code,contact_person,phone,email,address,created_by,status) VALUES
(1,'CUS-001','Công ty TNHH Giải pháp ABC','BUSINESS','0319876501','Nguyễn Văn An','0901111001','purchasing@abc.example','Quận 1, TP. Hồ Chí Minh',6,'ACTIVE'),
(2,'CUS-002','Trường học Thành Công','BUSINESS','0319876502','Trần Thị Mai','0901111002','admin@thanhcong.example','Quận 5, TP. Hồ Chí Minh',6,'ACTIVE'),
(3,'CUS-003','Cửa hàng Máy tính Hoàng Gia','BUSINESS','0319876503','Lê Hoàng Phúc','0901111003','order@hoanggia.example','Gò Vấp, TP. Hồ Chí Minh',6,'ACTIVE'),
(4,'CUS-004','Nguyễn Minh Khôi','INDIVIDUAL',NULL,'Nguyễn Minh Khôi','0901111004','khoi@example','Quận 3, TP. Hồ Chí Minh',6,'ACTIVE');

INSERT INTO products
(id,category_id,unit_id,sku,barcode,product_name,description,purchase_price,selling_price,min_stock,max_stock,reorder_point,lead_time_days,status)
VALUES
(1,1,1,'SKU-LAP-001','8938500000011','Laptop Lenovo ThinkBook 14','Laptop văn phòng 14 inch',14500000,16990000,5,80,10,14,'ACTIVE'),
(2,3,1,'SKU-MOU-001','8938500000028','Chuột Logitech B100','Chuột USB có dây',95000,149000,30,500,60,7,'ACTIVE'),
(3,3,1,'SKU-KB-001','8938500000035','Bàn phím Logitech K120','Bàn phím USB',180000,259000,20,300,40,7,'ACTIVE'),
(4,4,1,'SKU-ROU-001','8938500000042','Router TP-Link Archer C6','Router Wi-Fi băng tần kép',620000,890000,10,150,20,10,'ACTIVE'),
(5,2,3,'SKU-PAP-001','8938500000059','Giấy A4 Double A','Giấy in A4 định lượng 70gsm',72000,89000,50,1000,100,5,'ACTIVE'),
(6,1,1,'SKU-MON-001','8938500000066','Màn hình Dell P2422H','Màn hình 24 inch',3150000,3890000,5,100,10,14,'ACTIVE'),
(7,3,1,'SKU-USB-001','8938500000073','USB Kingston 64GB','USB 3.2 dung lượng 64GB',95000,159000,25,400,50,7,'ACTIVE'),
(8,2,2,'SKU-PEN-001','8938500000080','Bút bi Thiên Long TL-025','Hộp 20 bút bi xanh',42000,55000,40,500,80,4,'ACTIVE'),
(9,4,1,'SKU-SWI-001','8938500000097','Switch TP-Link 8 port','Switch Gigabit 8 cổng',390000,550000,10,200,20,10,'ACTIVE'),
(10,1,1,'SKU-SSD-001','8938500000103','SSD Kingston 500GB','SSD SATA 2.5 inch',850000,1090000,10,200,20,10,'ACTIVE');

INSERT INTO warehouses(id,warehouse_code,warehouse_name,address,phone,manager_user_id,status) VALUES
(1,'WH-HCM-01','Kho trung tâm TP.HCM','Khu công nghiệp Tân Bình, TP. Hồ Chí Minh','02871000001',3,'ACTIVE'),
(2,'WH-HCM-02','Kho chi nhánh Thủ Đức','TP. Thủ Đức, TP. Hồ Chí Minh','02871000002',3,'ACTIVE');

INSERT INTO warehouse_locations(id,warehouse_id,location_code,location_name,description) VALUES
(1,1,'A-01-01','Kệ A tầng 1','Khu thiết bị điện tử'),
(2,1,'A-01-02','Kệ A tầng 2','Khu phụ kiện máy tính'),
(3,1,'B-01-01','Kệ B tầng 1','Khu văn phòng phẩm'),
(4,1,'C-01-01','Kệ C tầng 1','Khu thiết bị mạng'),
(5,2,'TD-A-01','Kệ A chi nhánh','Khu hàng tổng hợp');

INSERT INTO inventory(id,warehouse_id,product_id,location_id,quantity_on_hand,quantity_reserved,average_cost,version) VALUES
(1,1,1,1,18,2,14500000,0),
(2,1,2,2,120,10,95000,0),
(3,1,3,2,85,5,180000,0),
(4,1,4,4,32,4,620000,0),
(5,1,5,3,240,20,72000,0),
(6,1,6,1,14,1,3150000,0),
(7,1,7,2,95,5,95000,0),
(8,1,8,3,180,0,42000,0),
(9,1,9,4,26,2,390000,0),
(10,1,10,2,40,3,850000,0),
(11,2,1,5,4,0,14500000,0),
(12,2,2,5,35,0,95000,0),
(13,2,4,5,8,0,620000,0),
(14,2,5,5,70,0,72000,0),
(15,2,7,5,18,0,95000,0);

-- Purchase order sample: PO-2026-0001 approved and partially received.
INSERT INTO purchase_orders
(id,po_number,supplier_id,warehouse_id,created_by,approved_by,order_date,expected_delivery_date,status,subtotal,discount_amount,tax_amount,total_amount,notes,approved_at)
VALUES
(1,'PO-2026-0001',1,1,5,2,'2026-11-20','2026-12-10','PARTIALLY_RECEIVED',15000000,0,1200000,16200000,'Đơn mua bổ sung thiết bị văn phòng', '2026-11-21 09:30:00'),
(2,'PO-2026-0002',3,1,5,NULL,'2026-12-03','2026-12-12','PENDING',3600000,0,288000,3888000,'Đơn mua văn phòng phẩm đang chờ duyệt',NULL),
(3,'PO-2026-0003',2,2,5,2,'2026-11-15','2026-11-25','RECEIVED',6200000,200000,480000,6480000,'Đơn mua thiết bị chi nhánh','2026-11-16 10:00:00');

INSERT INTO purchase_order_items(id,purchase_order_id,product_id,ordered_quantity,received_quantity,unit_price,discount_amount,line_total,notes) VALUES
(1,1,2,100,40,95000,0,9500000,'Nhập từng đợt'),
(2,1,3,30,30,180000,0,5400000,'Đã nhận đủ'),
(3,2,5,50,0,72000,0,3600000,'Chờ phê duyệt'),
(4,3,4,10,10,620000,0,6200000,'Đã nhận đủ');

INSERT INTO goods_receipts(id,receipt_number,purchase_order_id,warehouse_id,received_by,confirmed_by,receipt_date,status,notes,confirmed_at) VALUES
(1,'GR-2026-0001',1,1,4,3,'2026-11-28 10:15:00','CONFIRMED','Nhận đợt 1 của PO-2026-0001','2026-11-28 11:00:00'),
(2,'GR-2026-0002',3,2,4,3,'2026-11-24 14:00:00','CONFIRMED','Nhập đủ thiết bị cho chi nhánh','2026-11-24 14:30:00');

INSERT INTO goods_receipt_items(id,goods_receipt_id,purchase_order_item_id,product_id,location_id,expected_quantity,received_quantity,damaged_quantity,accepted_quantity,unit_cost,notes) VALUES
(1,1,1,2,2,100,40,1,39,95000,'01 sản phẩm móp vỏ, tách riêng xử lý'),
(2,1,2,3,2,30,30,0,30,180000,'Đủ số lượng'),
(3,2,4,4,5,10,10,0,10,620000,'Đủ số lượng');

-- Sales order sample: one shipped, one pending.
INSERT INTO sales_orders
(id,so_number,customer_id,warehouse_id,created_by,approved_by,order_date,required_delivery_date,status,subtotal,discount_amount,tax_amount,total_amount,shipping_address,notes,approved_at)
VALUES
(1,'SO-2026-0001',1,1,6,2,'2026-11-29','2026-12-02','SHIPPED',17139000,0,1371120,18510120,'Quận 1, TP. Hồ Chí Minh','Đơn bán thiết bị văn phòng','2026-11-29 15:00:00'),
(2,'SO-2026-0002',2,1,6,NULL,'2026-12-04','2026-12-09','PENDING',1780000,0,142400,1922400,'Quận 5, TP. Hồ Chí Minh','Đơn hàng trường học chờ duyệt',NULL);

INSERT INTO sales_order_items(id,sales_order_id,product_id,ordered_quantity,issued_quantity,unit_price,discount_amount,line_total,notes) VALUES
(1,1,2,10,10,149000,0,1490000,''),
(2,1,3,5,5,259000,0,1295000,''),
(3,1,4,10,10,890000,0,8900000,''),
(4,1,7,20,20,159000,0,3180000,''),
(5,2,5,20,0,89000,0,1780000,'Chờ duyệt');

INSERT INTO goods_issues(id,issue_number,sales_order_id,warehouse_id,prepared_by,confirmed_by,issue_date,status,carrier,tracking_number,notes,confirmed_at) VALUES
(1,'GI-2026-0001',1,1,4,3,'2026-11-30 09:00:00','CONFIRMED','Đơn vị vận chuyển nội bộ','ISCMS-TRACK-0001','Đã bàn giao đủ hàng','2026-11-30 10:00:00');

INSERT INTO goods_issue_items(id,goods_issue_id,sales_order_item_id,product_id,location_id,issued_quantity,unit_cost,notes) VALUES
(1,1,1,2,2,10,95000,''),
(2,1,2,3,2,5,180000,''),
(3,1,3,4,4,10,620000,''),
(4,1,4,7,2,20,95000,'');

-- Stocktake and adjustment examples.
INSERT INTO stocktakes(id,stocktake_number,warehouse_id,created_by,approved_by,stocktake_date,status,notes,completed_at) VALUES
(1,'ST-2026-0001',1,7,3,'2026-12-01','APPROVED','Kiểm kê định kỳ tháng 12','2026-12-01 16:00:00');

INSERT INTO stocktake_items(id,stocktake_id,product_id,system_quantity,counted_quantity,counted_by,counted_at,notes) VALUES
(1,1,2,120,119,4,'2026-12-01 10:00:00','Thiếu 01 chuột'),
(2,1,3,85,85,4,'2026-12-01 10:15:00','Khớp số liệu'),
(3,1,5,240,242,4,'2026-12-01 10:30:00','Thừa 02 ram giấy');

INSERT INTO stock_adjustments(id,adjustment_number,warehouse_id,requested_by,approved_by,adjustment_type,reason,status,requested_at,approved_at,applied_at) VALUES
(1,'ADJ-2026-0001',1,7,2,'CORRECTION','Điều chỉnh chênh lệch sau kiểm kê ST-2026-0001','APPLIED','2026-12-01 16:10:00','2026-12-01 16:30:00','2026-12-01 16:35:00');

INSERT INTO stock_adjustment_items(id,adjustment_id,product_id,quantity_delta,unit_cost,notes) VALUES
(1,1,2,-1,95000,'Điều chỉnh giảm theo kiểm kê'),
(2,1,5,2,72000,'Điều chỉnh tăng theo kiểm kê');

-- Transfer sample.
INSERT INTO stock_transfers(id,transfer_number,source_warehouse_id,destination_warehouse_id,requested_by,approved_by,status,requested_at,shipped_at,received_at,notes) VALUES
(1,'TR-2026-0001',1,2,3,2,'COMPLETED','2026-11-26 08:00:00','2026-11-26 13:00:00','2026-11-27 09:00:00','Điều chuyển hàng cho chi nhánh');

INSERT INTO stock_transfer_items(id,transfer_id,product_id,quantity,received_quantity,unit_cost) VALUES
(1,1,2,10,10,95000),
(2,1,5,20,20,72000);

-- Stock movement ledger sample. In production, create these rows in the
-- same transaction that updates inventory. These are demo history entries.
INSERT INTO stock_movements
(movement_code,product_id,warehouse_id,location_id,movement_type,quantity_delta,unit_cost,reference_type,reference_id,performed_by,occurred_at,notes)
VALUES
('MOV-DEMO-0001',2,1,2,'RECEIPT',39,95000,'GOODS_RECEIPT',1,3,'2026-11-28 11:00:00','Nhập 39 sản phẩm đạt chất lượng'),
('MOV-DEMO-0002',3,1,2,'RECEIPT',30,180000,'GOODS_RECEIPT',1,3,'2026-11-28 11:00:00','Nhập 30 bàn phím'),
('MOV-DEMO-0003',4,2,5,'RECEIPT',10,620000,'GOODS_RECEIPT',2,3,'2026-11-24 14:30:00','Nhập 10 router'),
('MOV-DEMO-0004',2,1,2,'ISSUE',-10,95000,'GOODS_ISSUE',1,3,'2026-11-30 10:00:00','Xuất theo đơn SO-2026-0001'),
('MOV-DEMO-0005',3,1,2,'ISSUE',-5,180000,'GOODS_ISSUE',1,3,'2026-11-30 10:00:00','Xuất theo đơn SO-2026-0001'),
('MOV-DEMO-0006',4,1,4,'ISSUE',-10,620000,'GOODS_ISSUE',1,3,'2026-11-30 10:00:00','Xuất theo đơn SO-2026-0001'),
('MOV-DEMO-0007',7,1,2,'ISSUE',-20,95000,'GOODS_ISSUE',1,3,'2026-11-30 10:00:00','Xuất theo đơn SO-2026-0001'),
('MOV-DEMO-0008',2,1,2,'ADJUSTMENT_OUT',-1,95000,'STOCK_ADJUSTMENT',1,2,'2026-12-01 16:35:00','Điều chỉnh kiểm kê'),
('MOV-DEMO-0009',5,1,3,'ADJUSTMENT_IN',2,72000,'STOCK_ADJUSTMENT',1,2,'2026-12-01 16:35:00','Điều chỉnh kiểm kê'),
('MOV-DEMO-0010',2,1,2,'TRANSFER_OUT',-10,95000,'STOCK_TRANSFER',1,3,'2026-11-26 13:00:00','Chuyển sang kho Thủ Đức'),
('MOV-DEMO-0011',2,2,5,'TRANSFER_IN',10,95000,'STOCK_TRANSFER',1,3,'2026-11-27 09:00:00','Nhận điều chuyển từ kho trung tâm');

INSERT INTO approval_records(entity_type,entity_id,approval_step,decision,requested_by,decided_by,requested_at,decided_at,comments) VALUES
('PURCHASE_ORDER',1,1,'APPROVED',5,2,'2026-11-20 10:00:00','2026-11-21 09:30:00','Đã duyệt đơn mua'),
('PURCHASE_ORDER',2,1,'PENDING',5,NULL,'2026-12-03 11:00:00',NULL,'Chờ quản lý phê duyệt'),
('SALES_ORDER',1,1,'APPROVED',6,2,'2026-11-29 14:00:00','2026-11-29 15:00:00','Đã duyệt đơn bán'),
('STOCK_ADJUSTMENT',1,1,'APPROVED',7,2,'2026-12-01 16:10:00','2026-12-01 16:30:00','Duyệt chênh lệch kiểm kê'),
('STOCK_TRANSFER',1,1,'APPROVED',3,2,'2026-11-26 08:00:00','2026-11-26 08:30:00','Duyệt điều chuyển');

INSERT INTO notifications(user_id,title,message,notification_type,reference_type,reference_id,is_read) VALUES
(5,'Đơn mua hàng đã được duyệt','PO-2026-0001 đã được phê duyệt.','SUCCESS','PURCHASE_ORDER',1,TRUE),
(2,'Đơn mua hàng chờ duyệt','PO-2026-0002 đang chờ phê duyệt.','APPROVAL','PURCHASE_ORDER',2,FALSE),
(3,'Cảnh báo tồn kho thấp','Laptop Lenovo ThinkBook 14 tại kho Thủ Đức đang dưới mức tồn tối thiểu.','LOW_STOCK','PRODUCT',1,FALSE),
(7,'Kiểm kê hoàn tất','Đợt kiểm kê ST-2026-0001 đã được duyệt.','SUCCESS','STOCKTAKE',1,TRUE),
(6,'Đơn bán hàng đã xuất','SO-2026-0001 đã được xuất kho.','SUCCESS','SALES_ORDER',1,FALSE);

INSERT INTO audit_logs(user_id,action,entity_type,entity_id,old_values,new_values,ip_address) VALUES
(1,'CREATE_USER','USER',2,NULL,JSON_OBJECT('username','manager','role','MANAGER'),'127.0.0.1'),
(5,'CREATE_PURCHASE_ORDER','PURCHASE_ORDER',1,NULL,JSON_OBJECT('po_number','PO-2026-0001','status','DRAFT'),'127.0.0.1'),
(2,'APPROVE_PURCHASE_ORDER','PURCHASE_ORDER',1,JSON_OBJECT('status','PENDING'),JSON_OBJECT('status','APPROVED'),'127.0.0.1'),
(3,'CONFIRM_GOODS_RECEIPT','GOODS_RECEIPT',1,JSON_OBJECT('status','PENDING_CONFIRMATION'),JSON_OBJECT('status','CONFIRMED'),'127.0.0.1'),
(6,'CREATE_SALES_ORDER','SALES_ORDER',1,NULL,JSON_OBJECT('so_number','SO-2026-0001'),'127.0.0.1'),
(3,'CONFIRM_GOODS_ISSUE','GOODS_ISSUE',1,JSON_OBJECT('status','PENDING_CONFIRMATION'),JSON_OBJECT('status','CONFIRMED'),'127.0.0.1');

INSERT INTO ai_forecasts(product_id,warehouse_id,forecast_date,horizon_days,predicted_quantity,lower_bound,upper_bound,model_name,model_version,evaluation_metric) VALUES
(2,1,'2026-12-07',7,18,14,22,'MovingAverageBaseline','1.0',JSON_OBJECT('mae',2.1,'note','Demo data')),
(3,1,'2026-12-07',7,9,6,12,'MovingAverageBaseline','1.0',JSON_OBJECT('mae',1.4,'note','Demo data')),
(5,1,'2026-12-07',14,42,35,49,'MovingAverageBaseline','1.0',JSON_OBJECT('mae',4.2,'note','Demo data')),
(7,1,'2026-12-07',30,55,45,65,'MovingAverageBaseline','1.0',JSON_OBJECT('mae',6.0,'note','Demo data'));

INSERT INTO ai_reorder_recommendations(product_id,warehouse_id,current_available,forecast_demand,lead_time_days,safety_stock,suggested_quantity,rationale,status) VALUES
(1,2,4,8,14,3,10,'Tồn khả dụng thấp hơn nhu cầu dự báo trong thời gian chờ hàng; nên bổ sung 10 chiếc.','NEW'),
(4,2,8,12,10,4,10,'Tồn kho gần mức đặt hàng lại; đề xuất bổ sung để duy trì tồn an toàn.','VIEWED'),
(5,1,220,42,5,20,0,'Tồn kho hiện tại đáp ứng nhu cầu dự báo; chưa cần đặt hàng.','NEW');

INSERT INTO ai_anomalies(product_id,warehouse_id,anomaly_type,severity,detected_value,explanation,status) VALUES
(2,1,'STOCKTAKE_VARIANCE','MEDIUM',JSON_OBJECT('system_quantity',120,'counted_quantity',119,'variance',-1),'Phát hiện chênh lệch 1 sản phẩm trong đợt kiểm kê.','ACKNOWLEDGED'),
(1,2,'LOW_STOCK','HIGH',JSON_OBJECT('available',4,'reorder_point',10),'Tồn khả dụng thấp hơn điểm đặt hàng lại.','OPEN');

INSERT INTO ai_assistant_conversations(id,user_id,title) VALUES
(1,2,'Phân tích tình hình tồn kho'),
(2,5,'Đề xuất kế hoạch nhập hàng');

INSERT INTO ai_assistant_messages(conversation_id,sender,message_text,metadata) VALUES
(1,'USER','Kho nào đang có sản phẩm dưới mức tồn tối thiểu?',NULL),
(1,'ASSISTANT','Kho Thủ Đức đang có Laptop Lenovo ThinkBook 14 với tồn khả dụng 4 chiếc, thấp hơn mức đặt hàng lại 10 chiếc.',JSON_OBJECT('source','inventory_summary','demo',TRUE)),
(2,'USER','Tôi nên ưu tiên nhập mặt hàng nào?',NULL),
(2,'ASSISTANT','Có thể ưu tiên Laptop Lenovo ThinkBook 14 tại kho Thủ Đức do tồn khả dụng thấp và thời gian cung ứng 14 ngày.',JSON_OBJECT('source','reorder_recommendations','demo',TRUE));

SET FOREIGN_KEY_CHECKS = 1;

-- IMPORTANT:
-- Sample inventory balances and movement ledger are illustrative fixtures.
-- In a real deployment, reconcile opening balances with the movement ledger.
-- The application must atomically update inventory and append movement rows.
