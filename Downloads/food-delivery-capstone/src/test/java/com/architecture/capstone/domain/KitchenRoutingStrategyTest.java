package com.architecture.capstone.domain;

import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.routing.CategoryBasedRoutingStrategy;
import com.architecture.capstone.domain.routing.KitchenRoutingStrategyFactory;
import com.architecture.capstone.domain.routing.LoadBalancedRoutingStrategy;
import com.architecture.capstone.domain.routing.RoutingPolicy;
import com.architecture.capstone.domain.vo.StationLoad;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KitchenRoutingStrategyTest {

    private final StationLoad grillBusy = new StationLoad(Map.of(KitchenStation.GRILL, 8, KitchenStation.WOK, 2));

    @Test
    void category_based_always_uses_primary_station() {
        var strategy = new CategoryBasedRoutingStrategy();
        assertThat(strategy.selectStation(MenuCategory.GRILLED_MEAT, grillBusy)).isEqualTo(KitchenStation.GRILL);
    }

    @Test
    void load_balanced_moves_work_to_least_loaded_capable_station() {
        var strategy = new LoadBalancedRoutingStrategy();
        assertThat(strategy.selectStation(MenuCategory.GRILLED_MEAT, grillBusy)).isEqualTo(KitchenStation.WOK);
    }

    @Test
    void load_balanced_prefers_primary_station_on_tie() {
        var strategy = new LoadBalancedRoutingStrategy();
        assertThat(strategy.selectStation(MenuCategory.GRILLED_MEAT, StationLoad.empty())).isEqualTo(KitchenStation.GRILL);
    }

    @Test
    void load_balanced_never_routes_to_an_incapable_station() {
        var strategy = new LoadBalancedRoutingStrategy();
        var fryerSwamped = new StationLoad(Map.of(KitchenStation.FRYER, 50));
        assertThat(strategy.selectStation(MenuCategory.FRIED_SIDE, fryerSwamped)).isEqualTo(KitchenStation.FRYER);
    }

    @Test
    void factory_maps_policy_to_strategy() {
        assertThat(KitchenRoutingStrategyFactory.create(RoutingPolicy.CATEGORY_BASED))
                .isInstanceOf(CategoryBasedRoutingStrategy.class);
        assertThat(KitchenRoutingStrategyFactory.create(RoutingPolicy.LOAD_BALANCED))
                .isInstanceOf(LoadBalancedRoutingStrategy.class);
    }
}
