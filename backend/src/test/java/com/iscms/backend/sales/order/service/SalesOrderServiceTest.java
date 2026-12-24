package com.iscms.backend.sales.order.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ForbiddenException;
import com.iscms.backend.inventory.service.InventoryQueryService;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.sales.issue.entity.GoodsIssueStatus;
import com.iscms.backend.sales.issue.repository.GoodsIssueRepository;
import com.iscms.backend.sales.order.entity.SalesOrder;
import com.iscms.backend.sales.order.entity.SalesOrderItem;
import com.iscms.backend.sales.order.entity.SalesOrderStatus;
import com.iscms.backend.sales.order.repository.SalesOrderRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesOrderServiceTest {

    @Mock
    private SalesOrderRepository soRepository;
    @Mock
    private GoodsIssueRepository issueRepository;
    @Mock
    private MasterDataQueryService masterDataQueryService;
    @Mock
    private WarehouseQueryService warehouseQueryService;
    @Mock
    private WarehouseScopeService warehouseScopeService;
    @Mock
    private InventoryQueryService inventoryQueryService;
    @Mock
    private InventoryTransactionService inventoryTransactionService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private SalesOrderService soService;

    private UserPrincipal salesUser;
    private UserPrincipal manager;
    private SalesOrder pendingSo;

    @BeforeEach
    void setUp() {
        salesUser = principal("sales01", "SALES_STAFF");
        manager = principal("mgr01", "MANAGER");

        pendingSo = new SalesOrder();
        pendingSo.setId(1L);
        pendingSo.setSoNumber("SO-TEST-01");
        pendingSo.setCustomerId(10L);
        pendingSo.setWarehouseId(20L);
        pendingSo.setStatus(SalesOrderStatus.PENDING);
        pendingSo.setCreatedBy("sales01");
        pendingSo.setSubmittedBy("sales01");

        SalesOrderItem item = new SalesOrderItem();
        item.setProductId(30L);
        item.setOrderedQuantity(new BigDecimal("4.000"));
        item.setIssuedQuantity(BigDecimal.ZERO);
        item.setUnitPrice(new BigDecimal("25.00"));
        item.setLineTotal(new BigDecimal("100.00"));
        pendingSo.replaceItems(List.of(item));
    }

    @Test
    void approve_sameCreator_throwsBusinessException() {
        when(soRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pendingSo));

        assertThatThrownBy(() -> soService.approve(1L, salesUser))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Maker-checker violation");
    }

    @Test
    void reject_outOfScope_throwsForbidden() {
        when(soRepository.findWithItemsById(1L)).thenReturn(Optional.of(pendingSo));
        doThrow(new ForbiddenException("Denied")).when(warehouseScopeService).assertCanAccessWarehouse(manager, 20L);

        assertThatThrownBy(() -> soService.reject(1L, null, manager))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void cancelApproved_withOnlyCancelledIssue_releasesReservation() {
        pendingSo.setStatus(SalesOrderStatus.APPROVED);
        when(soRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pendingSo));
        when(issueRepository.existsBySalesOrderIdAndStatusNot(1L, GoodsIssueStatus.CANCELLED)).thenReturn(false);
        when(soRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(masterDataQueryService.getCustomer(10L))
                .thenReturn(new MasterDataQueryService.CustomerSummary(10L, "CUST-1", "Cust", RecordStatus.ACTIVE));
        when(warehouseQueryService.getWarehouse(20L))
                .thenReturn(new WarehouseQueryService.WarehouseSummary(20L, "WH-1", "Main", WarehouseStatus.ACTIVE));
        when(masterDataQueryService.getProductsByIds(any())).thenReturn(Map.of());

        var res = soService.cancel(1L, salesUser);

        assertThat(res.status()).isEqualTo(SalesOrderStatus.CANCELLED);
        verify(inventoryTransactionService).releaseReservation(
                new InventoryTransactionService.ReleaseCommand(30L, 20L, new BigDecimal("4.000")));
    }

    private UserPrincipal principal(String username, String roleCode) {
        Role r = new Role();
        r.setCode(roleCode);
        User u = new User();
        u.setId(username.equals("sales01") ? 2L : 3L);
        u.setUsername(username);
        u.setEmail(username + "@iscms.local");
        u.setPasswordHash("x");
        u.setFullName(username);
        u.setStatus(UserStatus.ACTIVE);
        u.setRoles(Set.of(r));
        return UserPrincipal.from(u);
    }
}
