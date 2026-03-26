package com.incident;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    // find all incidents within radiusKm kilometres of the given lat/lon
    // uses the Haversine formula inside the database query
    @Query("""
        SELECT i FROM Incident i
        WHERE i.resolved = false
        AND (6371 * 2 * FUNCTION('asin', FUNCTION('sqrt',
              FUNCTION('power', FUNCTION('sin', (FUNCTION('radians', i.latitude) - FUNCTION('radians', :lat)) / 2), 2)
            + FUNCTION('cos', FUNCTION('radians', :lat))
            * FUNCTION('cos', FUNCTION('radians', i.latitude))
            * FUNCTION('power', FUNCTION('sin', (FUNCTION('radians', i.longitude) - FUNCTION('radians', :lon)) / 2), 2)
        ))) <= :radiusKm
        """)
    List<Incident> findNearby(
            @Param("lat") double lat,
            @Param("lon") double lon,
            @Param("radiusKm") double radiusKm
    );

    List<Incident> findByReportedBy(User user);
}
