package com.greenerp.core.stock;

import com.greenerp.core.common.PageResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/stock")
@RequiredArgsConstructor
public class StockController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final StockService stockService;

    @GetMapping("/levels")
    public List<StockDtos.StockLevelResponse> levels(
            @RequestParam(required = false) Long productId, @RequestParam(required = false) Long warehouseId) {
        return stockService.listLevels(productId, warehouseId);
    }

    @GetMapping("/movements")
    public PageResponse<StockDtos.MovementResponse> movements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return stockService.listMovements(productId, warehouseId, page, size);
    }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public StockDtos.MovementResponse entry(
            @Valid @RequestBody StockDtos.EntryRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return stockService.recordEntry(request, user);
    }

    @PostMapping("/exits")
    @ResponseStatus(HttpStatus.CREATED)
    public StockDtos.MovementResponse exit(
            @Valid @RequestBody StockDtos.ExitRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return stockService.recordExit(request, user);
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    public List<StockDtos.MovementResponse> transfer(
            @Valid @RequestBody StockDtos.TransferRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return stockService.recordTransfer(request, user);
    }
}
