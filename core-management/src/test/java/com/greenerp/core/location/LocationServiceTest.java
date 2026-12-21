package com.greenerp.core.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.ConflictException;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LocationServiceTest {

    @Mock
    private StorageLocationRepository locationRepository;
    @Mock
    private LocationStockRepository locationStockRepository;
    @Mock
    private WarehouseRepository warehouseRepository;

    @InjectMocks
    private LocationService service;

    @Test
    void locationIsCreatedInAnActiveWarehouseWithATrimmedCode() {
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(warehouse(true)));
        when(locationRepository.existsByWarehouseIdAndCodeIgnoreCase(1L, "A-01")).thenReturn(false);
        when(locationRepository.save(any(StorageLocation.class))).thenAnswer(call -> call.getArgument(0));

        LocationDtos.Response response = service.create(1L, new LocationDtos.Request(" A-01 ", "Allée A", "  "));

        assertThat(response.code()).isEqualTo("A-01");
        assertThat(response.description()).isNull();
        assertThat(response.active()).isTrue();
    }

    @Test
    void duplicateCodeInTheSameWarehouseIsRejected() {
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(warehouse(true)));
        when(locationRepository.existsByWarehouseIdAndCodeIgnoreCase(1L, "A-01")).thenReturn(true);

        assertThatThrownBy(() -> service.create(1L, new LocationDtos.Request("A-01", "Allée A", null)))
                .isInstanceOf(ConflictException.class);
        verify(locationRepository, never()).save(any(StorageLocation.class));
    }

    @Test
    void locationCannotBeCreatedInAnInactiveWarehouse() {
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(warehouse(false)));

        assertThatThrownBy(() -> service.create(1L, new LocationDtos.Request("A-01", "Allée A", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("désactivé");
    }

    @Test
    void locationHoldingStockCannotBeDeactivated() {
        StorageLocation location = location();
        when(locationRepository.findById(10L)).thenReturn(Optional.of(location));
        when(locationStockRepository.existsByLocationIdAndQuantityGreaterThan(10L, BigDecimal.ZERO)).thenReturn(true);

        assertThatThrownBy(() -> service.deactivate(10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("contient encore du stock");
        assertThat(location.isActive()).isTrue();
    }

    @Test
    void emptyLocationCanBeDeactivated() {
        StorageLocation location = location();
        when(locationRepository.findById(10L)).thenReturn(Optional.of(location));
        when(locationStockRepository.existsByLocationIdAndQuantityGreaterThan(10L, BigDecimal.ZERO)).thenReturn(false);

        assertThat(service.deactivate(10L).active()).isFalse();
    }

    private static Warehouse warehouse(boolean active) {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(1L);
        warehouse.setCode("WH-1");
        warehouse.setName("Entrepôt 1");
        warehouse.setActive(active);
        return warehouse;
    }

    private static StorageLocation location() {
        StorageLocation location = new StorageLocation();
        location.setId(10L);
        location.setCode("A-01");
        location.setName("Allée A");
        location.setWarehouse(warehouse(true));
        return location;
    }
}
