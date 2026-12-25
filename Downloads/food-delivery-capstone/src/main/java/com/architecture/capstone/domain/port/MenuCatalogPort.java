package com.architecture.capstone.domain.port;

import com.architecture.capstone.domain.vo.MenuItem;

import java.util.List;
import java.util.Optional;

/** Outbound port to the supporting Menu Catalog context (source of truth for prices and categories). */
public interface MenuCatalogPort {

    Optional<MenuItem> findBySku(String sku);

    List<MenuItem> findAll();
}
