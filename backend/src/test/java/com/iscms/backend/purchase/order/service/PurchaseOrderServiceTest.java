package com.iscms.backend.purchase.order.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ForbiddenException;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.purchase.order.entity.PurchaseOrder;
import com.iscms.backend.purchase.order.entity.PurchaseOrderItem;
import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;
import com.iscms.backend.purchase.order.repository.PurchaseOrderHistoryRepository;
import com.iscms.backend.purchase.order.repository.PurchaseOrderRepository;
import com.iscms.backend.purchase.receipt.entity.GoodsReceiptStatus;
import com.iscms.backend.purchase.receipt.repository.GoodsReceiptRepository;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.warehouse.entity.WarehouseStatus;
import com.iscms.backend.warehouse.service.WarehouseQueryService;
import com.iscms.backend.warehouse.service.WarehouseScopeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseOrderServiceTest {

    @Mock
    private PurchaseOrderRepository poRepository;
    @Mock
    private PurchaseOrderHistoryRepository historyRepository;
    @Mock
    private GoodsReceiptRepository receiptRepository;
    @Mock
    private MasterDataQueryService masterDataQueryService;
    @Mock
    private WarehouseQueryService warehouseQueryService;
    @Mock
    private WarehouseScopeService warehouseScopeService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private PurchaseOrderService poService;

    private UserPrincipal purchaser;
    private UserPrincipal manager;
    private PurchaseOrder pendingPo;

    @BeforeEach
    void setUp() {
        purchaser = principal("purch01", "PURCHASING_STAFF");
        manager = principal("mgr01", "MANAGER");

        pendingPo = new PurchaseOrder();
        pendingPo.setId(1L);
        pendingPo.setPoNumber("PO-TEST-01");
        pendingPo.setSupplierId(10L);
        pendingPo.setWarehouseId(20L);
        pendingPo.setStatus(PurchaseOrderStatus.PENDING);
        pendingPo.setCreatedBy("purch01");
        pendingPo.setSubmittedBy("purch01");
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setProductId(30L);
        item.setOrderedQuantity(new BigDecimal("5.000"));
        item.setReceivedQuantity(BigDecimal.ZERO);
        item.setUnitPrice(new BigDecimal("10.00"));
        item.setLineTotal(new BigDecimal("50.00"));
        pendingPo.replaceItems(List.of(item));
    }

    @Test
    void approve_sameCreator_throwsMakerCheckerBusinessException() {
        when(poRepository.findWithItemsById(1L)).thenReturn(Optional.of(pendingPo));

        assertThatThrownBy(() -> poService.approve(1L, purchaser))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Maker-checker violation");
    }

    @Test
    void approve_outOfWarehouseScope_throwsForbidden() {
        when(poRepository.findWithItemsById(1L)).thenReturn(Optional.of(pendingPo));
        doThrow(new ForbiddenException("Out of scope")).when(warehouseScopeService).assertCanAccessWarehouse(manager, 20L);

        assertThatThrownBy(() -> poService.approve(1L, manager))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void cancel_withOnlyCancelledReceipts_succeeds() {
        pendingPo.setStatus(PurchaseOrderStatus.APPROVED);
        when(poRepository.findWithItemsById(1L)).thenReturn(Optional.of(pendingPo));
        when(receiptRepository.existsByPurchaseOrderIdAndStatusNot(1L, GoodsReceiptStatus.CANCELLED)).thenReturn(false);
        when(poRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(masterDataQueryService.getSupplier(10L))
                .thenReturn(new MasterDataQueryService.SupplierSummary(10L, "SUP-1", "Supplier", RecordStatus.ACTIVE));
        when(warehouseQueryService.getWarehouse(20L))
                .thenReturn(new WarehouseQueryService.WarehouseSummary(20L, "WH-1", "Main", WarehouseStatus.ACTIVE));
        when(masterDataQueryService.getProductsByIds(any())).thenReturn(Map.of());

        var res = poService.cancel(1L, purchaser);
        assertThat(res.status()).isEqualTo(PurchaseOrderStatus.CANCELLED);
    }

    private UserPrincipal principal(String username, String roleCode) {
        Role r = new Role();
        r.setCode(roleCode);
        User u = new User();
        u.setId(username.equals("purch01") ? 2L : 3L);
        u.setUsername(username);
        u.setEmail(username + "@iscms.local");
        u.setPasswordHash("x");
        u.setFullName(username);
        u.setStatus(UserStatus.ACTIVE);
        u.setRoles(Set.of(r));
        return UserPrincipal.from(u);
    }
}
