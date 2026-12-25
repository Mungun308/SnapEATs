package com.architecture.capstone.domain.vo;

import com.architecture.capstone.domain.model.KitchenStation;

import java.util.EnumMap;
import java.util.Map;

/** Immutable snapshot of how many order lines are currently queued at each kitchen station. */
public record StationLoad(Map<KitchenStation, Integer> queuedLines) {

    public StationLoad {
        EnumMap<KitchenStation, Integer> copy = new EnumMap<>(KitchenStation.class);
        for (KitchenStation s : KitchenStation.values()) copy.put(s, 0);
        if (queuedLines != null) {
            queuedLines.forEach((station, count) -> {
                if (count == null || count < 0) throw new IllegalArgumentException("load must be >= 0");
                copy.put(station, count);
            });
        }
        queuedLines = Map.copyOf(copy);
    }

    public static StationLoad empty() {
        return new StationLoad(Map.of());
    }

    public int queuedAt(KitchenStation station) {
        return queuedLines.get(station);
    }

    /** Returns a new snapshot with one more line queued at the given station. */
    public StationLoad increment(KitchenStation station) {
        EnumMap<KitchenStation, Integer> copy = new EnumMap<>(queuedLines);
        copy.merge(station, 1, Integer::sum);
        return new StationLoad(copy);
    }
}
