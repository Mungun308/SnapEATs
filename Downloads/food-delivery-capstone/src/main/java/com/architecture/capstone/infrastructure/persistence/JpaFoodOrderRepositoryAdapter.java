package com.architecture.capstone.infrastructure.persistence;

import com.architecture.capstone.domain.model.FoodOrder;
import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.port.FoodOrderRepositoryPort;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.StationLoad;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Secondary (driven) adapter implementing the domain repository port with Spring Data JPA. */
@Component
class JpaFoodOrderRepositoryAdapter implements FoodOrderRepositoryPort {

    private final SpringDataFoodOrderRepository jpa;

    JpaFoodOrderRepositoryAdapter(SpringDataFoodOrderRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(FoodOrder order) {
        jpa.saveAndFlush(FoodOrderPersistenceMapper.toEntity(order));
    }

    @Override
    public Optional<FoodOrder> findById(OrderId id) {
        return jpa.findById(id.value()).map(FoodOrderPersistenceMapper::toDomain);
    }

    @Override
    public StationLoad currentStationLoad() {
        Map<KitchenStation, Integer> load = new EnumMap<>(KitchenStation.class);
        for (Object[] row : jpa.countQueuedLinesPerStation()) {
            load.put(KitchenStation.valueOf((String) row[0]), ((Number) row[1]).intValue());
        }
        return new StationLoad(load);
    }
}
