package com.iscms.backend.inventory.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.inventory.entity.MovementType;
import com.iscms.backend.inventory.entity.StockBalance;
import com.iscms.backend.inventory.repository.StockBalanceRepository;
import com.iscms.backend.inventory.repository.StockMovementRepository;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.warehouse.entity.WarehouseStatus;
import com.iscms.backend.warehouse.service.WarehouseQueryService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryTransactionServiceImplTest {

    @Mock
    private StockBalanceRepository balanceRepository;
    @Mock
    private StockMovementRepository movementRepository;
    @Mock
    private MasterDataQueryService masterDataQueryService;
    @Mock
    private WarehouseQueryService warehouseQueryService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private InventoryTransactionServiceImpl service;

    private MasterDataQueryService.ProductSummary product;
    private WarehouseQueryService.WarehouseSummary warehouse;

    @BeforeEach
    void setUp() {
        product = new MasterDataQueryService.ProductSummary(
                10L, "SKU-10", "Motor", 1L, 1L,
                new BigDecimal("100.00"), new BigDecimal("150.00"), new BigDecimal("5.000"),
                false, RecordStatus.ACTIVE
        );
        warehouse = new WarehouseQueryService.WarehouseSummary(1L, "WH-1", "Main", WarehouseStatus.ACTIVE);
    }

    @Test
    void recordInbound_calculatesWeightedAverageCostAndSavesMovement() {
        StockBalance existing = new StockBalance();
        existing.setId(1L);
        existing.setProductId(10L);
        existing.setWarehouseId(1L);
        existing.setQuantityOnHand(new BigDecimal("10.000"));
        existing.setAverageUnitCost(new BigDecimal("100.00"));

        when(movementRepository.existsByReferenceTypeAndReferenceIdAndReferenceLineIdAndMovementType(
                "GOODS_RECEIPT", 5L, 50L, MovementType.INBOUND_RECEIPT)).thenReturn(false);
        when(masterDataQueryService.getActiveProduct(10L)).thenReturn(product);
        when(warehouseQueryService.getActiveWarehouse(1L)).thenReturn(warehouse);
        when(balanceRepository.findByBalanceKeyForUpdate("10:1:0:")).thenReturn(Optional.of(existing));

        service.recordInbound(new InventoryTransactionService.InboundCommand(
                10L, 1L, null, "", null,
                new BigDecimal("10.000"), new BigDecimal("200.00"),
                "GOODS_RECEIPT", 5L, 50L, "GR-05", "Restock", "staff"
        ));

        assertThat(existing.getQuantityOnHand()).isEqualByComparingTo("20.000");
        assertThat(existing.getAverageUnitCost()).isEqualByComparingTo("150.00");
        verify(balanceRepository).save(existing);
        verify(movementRepository).save(any());
    }

    @Test
    void recordInbound_duplicateIdempotencyKey_throwsConflict() {
        when(movementRepository.existsByReferenceTypeAndReferenceIdAndReferenceLineIdAndMovementType(
                "GOODS_RECEIPT", 5L, 50L, MovementType.INBOUND_RECEIPT)).thenReturn(true);

        assertThatThrownBy(() -> service.recordInbound(new InventoryTransactionService.InboundCommand(
                10L, 1L, null, "", null,
                new BigDecimal("5.000"), new BigDecimal("100.00"),
                "GOODS_RECEIPT", 5L, 50L, "GR-05", "Dup", "staff"
        ))).isInstanceOf(ConflictException.class);
    }

    @Test
    void recordOutbound_insufficientStock_throwsBusinessException() {
        StockBalance existing = new StockBalance();
        existing.setId(1L);
        existing.setProductId(10L);
        existing.setWarehouseId(1L);
        existing.setQuantityOnHand(new BigDecimal("3.000"));
        existing.setQuantityReserved(new BigDecimal("1.000"));

        when(masterDataQueryService.getProduct(10L)).thenReturn(product);
        when(warehouseQueryService.getActiveWarehouse(1L)).thenReturn(warehouse);
        when(balanceRepository.findByProductAndWarehouseForUpdate(10L, 1L)).thenReturn(List.of(existing));

        assertThatThrownBy(() -> service.recordOutbound(new InventoryTransactionService.OutboundCommand(
                10L, 1L, null, null, new BigDecimal("3.000"), false,
                "GOODS_ISSUE", 9L, 90L, "GI-09", "Over available", "staff"
        ))).isInstanceOf(BusinessException.class)
                .hasMessageContaining("Insufficient stock");
    }

    @Test
    void receiveTransferIn_negativeReceivedOrDamaged_throwsBusinessException() {
        assertThatThrownBy(() -> service.receiveTransferIn(new InventoryTransactionService.TransferInCommand(
                10L, 2L, null, null, null,
                new BigDecimal("-2.000"), new BigDecimal("5.000"),
                11L, null, "TRF-11", "staff"
        ))).isInstanceOf(BusinessException.class)
                .hasMessageContaining(">= 0");
    }

    @Test
    void reserveAndReleaseStock_updatesReservedQuantity() {
        StockBalance existing = new StockBalance();
        existing.setId(1L);
        existing.setProductId(10L);
        existing.setWarehouseId(1L);
        existing.setQuantityOnHand(new BigDecimal("10.000"));
        existing.setQuantityReserved(BigDecimal.ZERO);

        when(balanceRepository.findByProductAndWarehouseForUpdate(10L, 1L)).thenReturn(List.of(existing));

        service.reserveStock(new InventoryTransactionService.ReserveCommand(10L, 1L, new BigDecimal("6.000")));
        assertThat(existing.getQuantityReserved()).isEqualByComparingTo("6.000");

        service.releaseReservation(new InventoryTransactionService.ReleaseCommand(10L, 1L, new BigDecimal("4.000")));
        assertThat(existing.getQuantityReserved()).isEqualByComparingTo("2.000");
        verify(balanceRepository, org.mockito.Mockito.times(2)).save(eq(existing));
    }
}
