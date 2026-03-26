package com.incident;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentRepository incidentRepository;

    public IncidentController(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    // POST /api/incidents
    // report a new incident
    // body: { "title": "...", "description": "...", "severity": "HIGH",
    //         "latitude": 23.8103, "longitude": 90.4125, "address": "..." }
    @PostMapping
    public ResponseEntity<Map<String, Object>> reportIncident(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal User currentUser) {

        Incident incident = new Incident();
        incident.setTitle((String) body.get("title"));
        incident.setDescription((String) body.get("description"));
        incident.setSeverity((String) body.get("severity"));
        incident.setLatitude(Double.parseDouble(body.get("latitude").toString()));
        incident.setLongitude(Double.parseDouble(body.get("longitude").toString()));
        incident.setAddress((String) body.get("address"));
        incident.setReportedBy(currentUser);

        incidentRepository.save(incident);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Incident reported successfully");
        response.put("incidentId", incident.getId());

        return ResponseEntity.ok(response);
    }

    // GET /api/incidents/nearby?latitude=23.8103&longitude=90.4125&radiusKm=5
    // get incidents near a location - no auth required
    @GetMapping("/nearby")
    public ResponseEntity<List<Map<String, Object>>> getNearbyIncidents(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(defaultValue = "5.0") double radiusKm) {

        List<Incident> incidents = incidentRepository.findNearby(latitude, longitude, radiusKm);

        // convert each incident to a map and add distance
        List<Map<String, Object>> response = new ArrayList<>();
        for (Incident incident : incidents) {
            double distance = calculateDistance(latitude, longitude,
                    incident.getLatitude(), incident.getLongitude());

            Map<String, Object> item = new HashMap<>();
            item.put("id", incident.getId());
            item.put("title", incident.getTitle());
            item.put("description", incident.getDescription());
            item.put("severity", incident.getSeverity());
            item.put("latitude", incident.getLatitude());
            item.put("longitude", incident.getLongitude());
            item.put("address", incident.getAddress());
            item.put("reportedBy", incident.getReportedBy().getFullName());
            item.put("reportedAt", incident.getReportedAt().toString());
            item.put("distanceKm", Math.round(distance * 100.0) / 100.0);

            response.add(item);
        }

        return ResponseEntity.ok(response);
    }

    // GET /api/incidents/mine
    // get all incidents reported by the current user
    @GetMapping("/mine")
    public ResponseEntity<List<Map<String, Object>>> getMyIncidents(
            @AuthenticationPrincipal User currentUser) {

        List<Incident> incidents = incidentRepository.findByReportedBy(currentUser);

        List<Map<String, Object>> response = new ArrayList<>();
        for (Incident incident : incidents) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", incident.getId());
            item.put("title", incident.getTitle());
            item.put("severity", incident.getSeverity());
            item.put("latitude", incident.getLatitude());
            item.put("longitude", incident.getLongitude());
            item.put("address", incident.getAddress());
            item.put("resolved", incident.isResolved());
            item.put("reportedAt", incident.getReportedAt().toString());
            response.add(item);
        }

        return ResponseEntity.ok(response);
    }

    // GET /api/incidents/{id}
    // get one incident by id
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getIncident(@PathVariable Long id) {
        Optional<Incident> optional = incidentRepository.findById(id);

        if (optional.isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("message", "Incident not found");
            return ResponseEntity.status(404).body(error);
        }

        Incident incident = optional.get();

        Map<String, Object> response = new HashMap<>();
        response.put("id", incident.getId());
        response.put("title", incident.getTitle());
        response.put("description", incident.getDescription());
        response.put("severity", incident.getSeverity());
        response.put("latitude", incident.getLatitude());
        response.put("longitude", incident.getLongitude());
        response.put("address", incident.getAddress());
        response.put("resolved", incident.isResolved());
        response.put("reportedBy", incident.getReportedBy().getFullName());
        response.put("reportedAt", incident.getReportedAt().toString());

        return ResponseEntity.ok(response);
    }

    // PATCH /api/incidents/{id}/resolve
    // mark an incident as resolved
    @PatchMapping("/{id}/resolve")
    public ResponseEntity<Map<String, Object>> resolveIncident(
            @PathVariable Long id,
            @AuthenticationPrincipal User currentUser) {

        Optional<Incident> optional = incidentRepository.findById(id);

        if (optional.isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("message", "Incident not found");
            return ResponseEntity.status(404).body(error);
        }

        Incident incident = optional.get();

        // only the reporter can resolve it
        if (!incident.getReportedBy().getId().equals(currentUser.getId())) {
            Map<String, Object> error = new HashMap<>();
            error.put("message", "You can only resolve your own incidents");
            return ResponseEntity.status(403).body(error);
        }

        incident.setResolved(true);
        incidentRepository.save(incident);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Incident marked as resolved");

        return ResponseEntity.ok(response);
    }

    // DELETE /api/incidents/{id}
    // delete an incident
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteIncident(
            @PathVariable Long id,
            @AuthenticationPrincipal User currentUser) {

        Optional<Incident> optional = incidentRepository.findById(id);

        if (optional.isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("message", "Incident not found");
            return ResponseEntity.status(404).body(error);
        }

        Incident incident = optional.get();

        // only the reporter can delete it
        if (!incident.getReportedBy().getId().equals(currentUser.getId())) {
            Map<String, Object> error = new HashMap<>();
            error.put("message", "You can only delete your own incidents");
            return ResponseEntity.status(403).body(error);
        }

        incidentRepository.delete(incident);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Incident deleted");

        return ResponseEntity.ok(response);
    }

    // Haversine formula - calculates distance between two lat/lon points in km
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        double earthRadiusKm = 6371.0;

        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1))
                 * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.asin(Math.sqrt(a));

        return earthRadiusKm * c;
    }
}
