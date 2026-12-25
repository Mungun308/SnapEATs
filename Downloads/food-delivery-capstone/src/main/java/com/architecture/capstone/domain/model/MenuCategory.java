package com.architecture.capstone.domain.model;

import java.util.List;

/**
 * Category of a menu item. Knows which kitchen stations are <em>capable</em> of preparing it;
 * the first station in the list is the primary (preferred) station.
 */
public enum MenuCategory {
    BURGER(List.of(KitchenStation.GRILL)),
    GRILLED_MEAT(List.of(KitchenStation.GRILL, KitchenStation.WOK)),
    NOODLES(List.of(KitchenStation.WOK, KitchenStation.GRILL)),
    FRIED_SIDE(List.of(KitchenStation.FRYER)),
    SALAD(List.of(KitchenStation.COLD_PREP)),
    DESSERT(List.of(KitchenStation.PASTRY, KitchenStation.COLD_PREP)),
    DRINK(List.of(KitchenStation.BEVERAGE));

    private final List<KitchenStation> capableStations;

    MenuCategory(List<KitchenStation> capableStations) {
        this.capableStations = List.copyOf(capableStations);
    }

    public KitchenStation primaryStation() {
        return capableStations.get(0);
    }

    public List<KitchenStation> capableStations() {
        return capableStations;
    }
}
