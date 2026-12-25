package com.architecture.capstone.application.dto;

import java.math.BigDecimal;
import java.util.List;

/** Menu entry as shown to the ordering client. */
public record MenuItemView(String sku, String name, String category, BigDecimal unitPrice, String currency,
                           List<String> capableStations) {
}
