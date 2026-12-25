package com.architecture.capstone.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

/** Spring Data repository - an infrastructure detail hidden behind FoodOrderRepositoryPort. */
interface SpringDataFoodOrderRepository extends JpaRepository<FoodOrderJpaEntity, UUID> {

    @Query("""
            select l.station, count(l)
            from FoodOrderJpaEntity o join o.lines l
            where o.status = 'IN_KITCHEN' and l.status = 'QUEUED' and l.station is not null
            group by l.station
            """)
    List<Object[]> countQueuedLinesPerStation();
}
