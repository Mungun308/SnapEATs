package com.architecture.capstone.domain.port;

import com.architecture.capstone.domain.model.FoodOrder;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.StationLoad;

import java.util.Optional;

/** Outbound (driven) port: persistence of FoodOrder aggregates. Implemented by the JPA adapter. */
public interface FoodOrderRepositoryPort {

    void save(FoodOrder order);

    Optional<FoodOrder> findById(OrderId id);

    /** Queued (not yet prepared) lines per station across all orders currently in the kitchen. */
    StationLoad currentStationLoad();
}
