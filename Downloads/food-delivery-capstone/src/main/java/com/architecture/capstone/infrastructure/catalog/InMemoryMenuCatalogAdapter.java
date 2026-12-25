package com.architecture.capstone.infrastructure.catalog;

import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.port.MenuCatalogPort;
import com.architecture.capstone.domain.vo.MenuItem;
import com.architecture.capstone.domain.vo.Money;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Adapter for the supporting Menu Catalog context. In production this would call the Catalog service;
 * for the capstone a fixed in-memory menu keeps the core context testable.
 */
@Component
class InMemoryMenuCatalogAdapter implements MenuCatalogPort {

    private final Map<String, MenuItem> items = new LinkedHashMap<>();

    InMemoryMenuCatalogAdapter() {
        add("BRG-001", "Classic Beef Burger", MenuCategory.BURGER, 18_500);
        add("GRL-010", "Khorkhog Lamb Skewer", MenuCategory.GRILLED_MEAT, 24_000);
        add("NDL-020", "Tsuivan (Stir-fried Noodles)", MenuCategory.NOODLES, 16_000);
        add("FRY-030", "Khuushuur (Fried Meat Pastry) x3", MenuCategory.FRIED_SIDE, 9_000);
        add("FRY-031", "French Fries", MenuCategory.FRIED_SIDE, 6_500);
        add("SLD-040", "Garden Salad", MenuCategory.SALAD, 11_000);
        add("DST-050", "Boortsog with Honey", MenuCategory.DESSERT, 7_000);
        add("DRK-060", "Suutei Tsai (Milk Tea)", MenuCategory.DRINK, 3_500);
        add("DRK-061", "Sea-buckthorn Juice", MenuCategory.DRINK, 5_000);
    }

    private void add(String sku, String name, MenuCategory category, long priceMnt) {
        items.put(sku, new MenuItem(sku, name, category, Money.mnt(priceMnt)));
    }

    @Override
    public Optional<MenuItem> findBySku(String sku) {
        return Optional.ofNullable(items.get(sku));
    }

    @Override
    public List<MenuItem> findAll() {
        return List.copyOf(items.values());
    }
}
