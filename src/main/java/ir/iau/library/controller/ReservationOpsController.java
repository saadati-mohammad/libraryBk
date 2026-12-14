package ir.iau.library.controller;

import ir.iau.library.entity.Reservation;
import ir.iau.library.entity.ReservationStatus;
import ir.iau.library.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationOpsController {
    private final ReservationRepository reservationRepository;

    @PostMapping("/{id}/suspend")
    public Map<String,Object> suspend(@PathVariable Long id, @RequestBody Map<String,String> body) {
        Reservation r = reservationRepository.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Reservation not found"));
        r.setSuspendedUntil(LocalDate.parse(body.get("until")));
        reservationRepository.save(r);
        return Map.of("id", id, "suspendedUntil", r.getSuspendedUntil().toString());
    }

    @PostMapping("/{id}/resume")
    public Map<String,Object> resume(@PathVariable Long id) {
        Reservation r = reservationRepository.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Reservation not found"));
        r.setSuspendedUntil(null);
        reservationRepository.save(r);
        return Map.of("id", id, "resumed", true);
    }

    @PostMapping("/{id}/pickup-location")
    public Map<String,Object> pickupLocation(@PathVariable Long id, @RequestBody Map<String,String> body) {
        Reservation r = reservationRepository.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Reservation not found"));
        r.setPickupLocation(body.get("pickupLocation"));
        reservationRepository.save(r);
        return Map.of("id", id, "pickupLocation", r.getPickupLocation());
    }
}
