package com.architecture.capstone.application.dto;

import java.util.Map;

/** Current queue length per kitchen station plus the active routing policy. */
public record StationLoadView(String routingPolicy, Map<String, Integer> queuedLinesPerStation) {
}
