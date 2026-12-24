package com.iscms.backend.inventory.transfer.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.inventory.service.InventoryQueryService;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.inventory.transfer.dto.CreateStockTransferRequest;
import com.iscms.backend.inventory.transfer.dto.ReceiveStockTransferRequest;
import com.iscms.backend.inventory.transfer.entity.StockTransfer;
import com.iscms.backend.inventory.transfer.entity.StockTransferItem;
import com.iscms.backend.inventory.transfer.entity.StockTransferStatus;
import com.iscms.backend.inventory.transfer.repository.StockTransferRepository;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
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
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockTransferServiceTest {

    @Mock
    private StockTransferRepository transferRepository;
    @Mock
    private InventoryQueryService inventoryQueryService;
    @Mock
    private InventoryTransactionService inventoryTransactionService;
    @Mock
    private MasterDataQueryService masterDataQueryService;
    @Mock
    private WarehouseQueryService warehouseQueryService;
    @Mock
    private WarehouseScopeService warehouseScopeService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private StockTransferService transferService;

    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        Role r = new Role();
        r.setCode("WAREHOUSE_MANAGER");
        User u = new User();
        u.setId(5L);
        u.setUsername("whmgr");
        u.setEmail("whmgr@iscms.local");
        u.setPasswordHash("x");
        u.setFullName("WH Mgr");
        u.setStatus(UserStatus.ACTIVE);
        u.setRoles(Set.of(r));
        actor = UserPrincipal.from(u);
    }

    @Test
    void create_sameSourceAndDestWarehouse_throwsBusinessException() {
        var req = new CreateStockTransferRequest(1L, 1L, "Same WH",
                List.of(new CreateStockTransferRequest.TransferItemInput(10L, null, null, null, new BigDecimal("2.000"))));

        assertThatThrownBy(() -> transferService.create(req, actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("must be different");
    }

    @Test
    void receive_duplicateTransferItemExceedingRemaining_throwsBusinessException() {
        StockTransfer t = new StockTransfer();
        t.setId(1L);
        t.setTransferNumber("TRF-01");
        t.setSourceWarehouseId(1L);
        t.setDestWarehouseId(2L);
        t.setStatus(StockTransferStatus.IN_TRANSIT);

        StockTransferItem item = new StockTransferItem();
        item.setId(100L);
        item.setProductId(10L);
        item.setRequestedQuantity(new BigDecimal("5.000"));
        item.setShippedQuantity(new BigDecimal("5.000"));
        item.setReceivedQuantity(BigDecimal.ZERO);
        item.setDamagedQuantity(BigDecimal.ZERO);
        t.replaceItems(List.of(item));

        when(transferRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(t));

        var req = new ReceiveStockTransferRequest(List.of(
                new ReceiveStockTransferRequest.ReceiveItemInput(100L, null, new BigDecimal("3.000"), BigDecimal.ZERO),
                new ReceiveStockTransferRequest.ReceiveItemInput(100L, null, new BigDecimal("3.000"), BigDecimal.ZERO)
        ));

        assertThatThrownBy(() -> transferService.receive(1L, req, actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("exceeds remaining in-transit quantity");
    }
}
