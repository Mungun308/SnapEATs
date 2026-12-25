package com.architecture.capstone.domain.routing;

/** Business names of the available kitchen routing algorithms. */
public enum RoutingPolicy {
    /** Always the category's primary station - predictable, good for small kitchens. */
    CATEGORY_BASED,
    /** Least-loaded capable station - spreads the lunch rush across GRILL/WOK etc. */
    LOAD_BALANCED
}
