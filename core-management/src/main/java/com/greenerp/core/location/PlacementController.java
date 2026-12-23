package com.greenerp.core.location;

import com.greenerp.core.common.PageResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/stock/placements")
@RequiredArgsConstructor
public class PlacementController {

    private final PlacementService placementService;

    @GetMapping
    public List<LocationDtos.PlacementResponse> placements(
            @RequestParam(required = false) Long productId, @RequestParam(required = false) Long warehouseId) {
        return placementService.placements(productId, warehouseId);
    }

    @PostMapping("/moves")
    @ResponseStatus(HttpStatus.CREATED)
    public LocationDtos.PlacementResponse move(
            @Valid @RequestBody LocationDtos.MoveRequest request,
            Principal principal) {
        return placementService.move(request, principal.getName());
    }

    @GetMapping("/movements")
    public PageResponse<LocationDtos.LocationMovementResponse> movements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return placementService.movements(productId, warehouseId, page, size);
    }
}
