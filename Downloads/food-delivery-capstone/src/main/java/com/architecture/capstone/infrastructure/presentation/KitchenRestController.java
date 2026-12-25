package com.architecture.capstone.infrastructure.presentation;

import com.architecture.capstone.application.FoodOrderApplicationService;
import com.architecture.capstone.application.dto.MenuItemView;
import com.architecture.capstone.application.dto.StationLoadView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read-only endpoints for the kitchen manager and the ordering client. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Kitchen & Menu")
public class KitchenRestController {

    private final FoodOrderApplicationService service;

    public KitchenRestController(FoodOrderApplicationService service) {
        this.service = service;
    }

    @GetMapping("/kitchen/stations/load")
    @Operation(summary = "Queued lines per kitchen station and the active routing policy")
    public StationLoadView stationLoad() {
        return service.currentStationLoad();
    }

    @GetMapping("/menu")
    @Operation(summary = "Orderable menu items with their category and capable stations")
    public List<MenuItemView> menu() {
        return service.menu();
    }
}
