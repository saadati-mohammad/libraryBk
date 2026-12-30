package ir.iau.library.service;

import ir.iau.library.entity.Book;
import ir.iau.library.entity.Person;
import ir.iau.library.entity.Reservation;
import ir.iau.library.entity.ReservationStatus;
import ir.iau.library.dto.CreateLoanRequestDto;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.repository.ReservationRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.Clock;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final PersonRepository personRepository;
    private final BookRepository bookRepository;
    private final BookLoanService bookLoanService;
    private final AppSettingService appSettingService;
    private final AuditEventService auditEventService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private NotificationService notificationService;
    @org.springframework.beans.factory.annotation.Autowired
    private Clock clock = Clock.systemDefaultZone();

    private static final int DEFAULT_MAX_ACTIVE_RESERVATIONS = 3;

    public Reservation createReservation(Long personId, Long bookId, LocalDate expiryDate) {
        return createReservation(personId, bookId, expiryDate, "system");
    }

    public Reservation createReservation(Long personId, Long bookId, LocalDate expiryDate, String actor) {
        // Use the same Person -> Book lock order as checkout to serialize member caps.
        Person person = personRepository.findByIdForUpdate(personId)
                .orElseThrow(() -> new EntityNotFoundException("Person not found"));
        // Serialize duplicate checks for the same title to close the create/create race.
        Book book = bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new EntityNotFoundException("Book not found"));

        if (expiryDate != null && expiryDate.isBefore(LocalDate.now(clock))) {
            throw new IllegalArgumentException("expiryDate cannot be in the past");
        }

        // A soft-deleted (inactive) person or book must not accept new reservations.
        if (!Boolean.TRUE.equals(person.getActive())) {
            throw new IllegalStateException("Person is not active and cannot reserve books.");
        }
        if (!Boolean.TRUE.equals(book.getActive())) {
            throw new IllegalStateException("Book is not active and cannot be reserved.");
        }

        // Guard against duplicate active reservations for the same person/book.
        reservationRepository.findFirstByPersonAndBookAndStatus(person, book, ReservationStatus.ACTIVE)
                .ifPresent(existing -> {
                    throw new IllegalStateException("An active reservation already exists for this person and book.");
                });

        int maxReservations = resolveMaxReservations(person);
        long activeReservations = reservationRepository.countByPersonIdAndStatus(personId, ReservationStatus.ACTIVE);
        if (activeReservations >= maxReservations) {
            throw new IllegalStateException("Member has reached the maximum number of active reservations (" + maxReservations + ").");
        }

        Reservation reservation = Reservation.builder()
                .person(person)
                .book(book)
                .reservationDate(LocalDate.now(clock))
                .expiryDate(expiryDate)
                .status(ReservationStatus.ACTIVE)
                .build();

        Reservation saved = reservationRepository.save(reservation);
        reindexQueue(book);
        recordReservationChange(saved, "RESERVATION_CREATED", actor,
                Map.of("expiryDate", expiryDate == null ? "" : expiryDate.toString()));
        return saved;
    }

    @org.springframework.transaction.annotation.Transactional(
            isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Reservation fulfillReservation(Long reservationId) {
        return fulfillReservation(reservationId, "system");
    }

    public Reservation fulfillReservation(Long reservationId, String actor) {
        // Read identifiers first, then take the same global lock order as checkout:
        // Person -> Book -> Reservation. Acquiring the reservation lock first can deadlock
        // with a concurrent checkout that already owns Person/Book and later fulfills its hold.
        Reservation reference = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new EntityNotFoundException("Reservation not found"));
        Long personId = reference.getPerson().getId();
        Long bookId = reference.getBook().getId();

        Person person = personRepository.findByIdForUpdate(personId)
                .orElseThrow(() -> new EntityNotFoundException("Person not found"));
        Book book = bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new EntityNotFoundException("Book not found"));
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new EntityNotFoundException("Reservation not found"));

        if (!personId.equals(reservation.getPerson().getId())
                || !bookId.equals(reservation.getBook().getId())) {
            throw new IllegalStateException("Reservation ownership changed; reload before fulfilling");
        }
        // Only the first, non-suspended and unexpired active reservation may be checked out.
        requireActive(reservation);
        LocalDate today = LocalDate.now(clock);
        if (reservation.getExpiryDate() != null && reservation.getExpiryDate().isBefore(today)) {
            throw new IllegalStateException("The reservation has expired and cannot be fulfilled");
        }
        if (reservation.getSuspendedUntil() != null && reservation.getSuspendedUntil().isAfter(today)) {
            throw new IllegalStateException("A suspended reservation cannot be fulfilled");
        }
        List<Reservation> queue = reservationRepository.findQueueByBook(book, ReservationStatus.ACTIVE, today);
        if (queue.isEmpty() || !reservationId.equals(queue.get(0).getId())) {
            throw new IllegalStateException("Only the first active reservation in the queue can be fulfilled");
        }

        // A fulfilled reservation is an actual checkout. The loan service re-enters the
        // already-held Person/Book locks and applies all member and copy-capacity rules.
        CreateLoanRequestDto loanRequest = new CreateLoanRequestDto();
        loanRequest.setPersonId(person.getId());
        loanRequest.setBookId(book.getId());
        bookLoanService.createLoan(loanRequest);

        reservation.setStatus(ReservationStatus.FULFILLED);
        Reservation saved = reservationRepository.save(reservation);
        reindexQueue(book);
        recordReservationChange(saved, "RESERVATION_FULFILLED", actor, Map.of("loanCreated", true));
        return saved;
    }

    public Reservation cancelReservation(Long reservationId) {
        return cancelReservation(reservationId, "system");
    }

    public Reservation cancelReservation(Long reservationId, String actor) {
        Reservation reservation = lockForMutation(reservationId);
        requireActive(reservation);
        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);
        reindexQueue(saved.getBook());
        recordReservationChange(saved, "RESERVATION_CANCELLED", actor, null);
        notifyReservationEvent(saved, "RESERVATION_CANCELLED", "رزرو لغو شد",
                "رزرو کتاب «" + (saved.getBook() != null ? saved.getBook().getTitle() : "") + "» لغو شد.");
        return saved;
    }

    /** Member-scoped cancellation; locks Person -> Book -> Reservation before checking ownership. */
    public Reservation cancelReservationForPerson(Long reservationId, Long personId) {
        return cancelReservationForPerson(reservationId, personId, "member");
    }

    public Reservation cancelReservationForPerson(Long reservationId, Long personId, String actor) {
        Reservation reservation = lockForMutation(reservationId);
        if (!reservation.getPerson().getId().equals(personId)) {
            throw new AccessDeniedException("Reservation belongs to another member");
        }
        requireActive(reservation);
        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);
        reindexQueue(saved.getBook());
        recordReservationChange(saved, "RESERVATION_CANCELLED_BY_MEMBER", actor, Map.of("personId", personId));
        notifyReservationEvent(saved, "RESERVATION_CANCELLED", "رزرو لغو شد",
                "رزرو کتاب «" + (saved.getBook() != null ? saved.getBook().getTitle() : "") + "» لغو شد.");
        return saved;
    }

    public Reservation suspendReservation(Long reservationId, LocalDate until, String actor) {
        if (until == null || !until.isAfter(LocalDate.now(clock))) {
            throw new IllegalArgumentException("Suspension date must be after today");
        }
        Reservation reservation = lockForMutation(reservationId);
        requireActive(reservation);
        reservation.setSuspendedUntil(until);
        Reservation saved = reservationRepository.save(reservation);
        reindexQueue(saved.getBook());
        recordReservationChange(saved, "RESERVATION_SUSPENDED", actor, Map.of("until", until.toString()));
        return saved;
    }

    public Reservation resumeReservation(Long reservationId, String actor) {
        Reservation reservation = lockForMutation(reservationId);
        requireActive(reservation);
        reservation.setSuspendedUntil(null);
        Reservation saved = reservationRepository.save(reservation);
        reindexQueue(saved.getBook());
        recordReservationChange(saved, "RESERVATION_RESUMED", actor, Map.of());
        return saved;
    }

    public Reservation updatePickupDetails(Long reservationId, String location,
                                           LocalDate pickupExpiryDate, String actor) {
        String safeLocation = location == null ? "" : location.trim();
        if (safeLocation.isEmpty() || safeLocation.length() > 200) {
            throw new IllegalArgumentException("A pickup location of 1 to 200 characters is required");
        }
        if (pickupExpiryDate != null && pickupExpiryDate.isBefore(LocalDate.now(clock))) {
            throw new IllegalArgumentException("Pickup expiry date cannot be in the past");
        }
        Reservation reservation = lockForMutation(reservationId);
        requireActive(reservation);
        reservation.setPickupLocation(safeLocation);
        reservation.setPickupExpiryDate(pickupExpiryDate);
        Reservation saved = reservationRepository.save(reservation);
        Map<String, Object> detail = new java.util.HashMap<>();
        detail.put("pickupLocation", safeLocation);
        detail.put("pickupExpiryDate", pickupExpiryDate == null ? "" : pickupExpiryDate.toString());
        recordReservationChange(saved, "RESERVATION_PICKUP_DETAILS_UPDATED", actor, detail);
        return saved;
    }

    private Reservation lockForMutation(Long reservationId) {
        Reservation reference = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new EntityNotFoundException("Reservation not found"));
        Long personId = reference.getPerson().getId();
        Long bookId = reference.getBook().getId();
        personRepository.findByIdForUpdate(personId)
                .orElseThrow(() -> new EntityNotFoundException("Person not found"));
        bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new EntityNotFoundException("Book not found"));
        Reservation locked = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new EntityNotFoundException("Reservation not found"));
        if (!personId.equals(locked.getPerson().getId()) || !bookId.equals(locked.getBook().getId())) {
            throw new IllegalStateException("Reservation links changed; reload before continuing");
        }
        return locked;
    }

    private static void requireActive(Reservation reservation) {
        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new IllegalStateException("Only an active reservation can be changed");
        }
    }

    private void recordReservationChange(Reservation reservation, String action, String actor,
                                         Map<String, Object> detail) {
        Map<String, Object> values = detail == null ? new java.util.HashMap<>() : new java.util.HashMap<>(detail);
        values.put("bookId", reservation.getBook().getId());
        values.put("personId", reservation.getPerson().getId());
        values.put("queuePosition", reservation.getQueuePosition());
        String auditActor = actor == null || actor.isBlank() ? "system" : actor;
        auditEventService.record(auditActor, action, "Reservation",
                String.valueOf(reservation.getId()), values);
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Reservation get(Long reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> new EntityNotFoundException("Reservation not found"));
    }

    public List<Reservation> getActiveReservations() {
        return reservationRepository.findByStatusOrderByReservationDateAscIdAsc(ReservationStatus.ACTIVE);
    }

    public List<Reservation> expireOverdueReservations() {
        LocalDate today = LocalDate.now(clock);
        List<Reservation> candidates = reservationRepository.findByExpiryDateBeforeAndStatus(
                today, ReservationStatus.ACTIVE);
        if (candidates.isEmpty()) return List.of();

        // Match the global mutation lock order: Person -> Book -> Reservation.
        List<Long> personIds = candidates.stream().map(row -> row.getPerson().getId())
                .distinct().sorted().toList();
        List<Long> bookIds = candidates.stream().map(row -> row.getBook().getId())
                .distinct().sorted().toList();
        personIds.forEach(personId -> personRepository.findByIdForUpdate(personId)
                .orElseThrow(() -> new EntityNotFoundException("Person not found")));
        java.util.Map<Long, Book> lockedBooks = new java.util.LinkedHashMap<>();
        for (Long bookId : bookIds) {
            Book book = bookRepository.findByIdForUpdate(bookId)
                    .orElseThrow(() -> new EntityNotFoundException("Book not found"));
            lockedBooks.put(bookId, book);
        }

        List<Reservation> saved = new java.util.ArrayList<>();
        List<Long> reservationIds = candidates.stream().map(Reservation::getId).sorted().toList();
        for (Long reservationId : reservationIds) {
            Reservation row = reservationRepository.findByIdForUpdate(reservationId)
                    .orElseThrow(() -> new EntityNotFoundException("Reservation not found"));
            if (row.getStatus() == ReservationStatus.ACTIVE && row.getExpiryDate() != null
                    && row.getExpiryDate().isBefore(today)) {
                row.setStatus(ReservationStatus.EXPIRED);
                saved.add(reservationRepository.save(row));
            }
        }
        lockedBooks.values().forEach(this::reindexQueue);
        for (Reservation row : saved) {
            recordReservationChange(row, "RESERVATION_EXPIRED", "system", Map.of());
            notifyReservationEvent(row, "RESERVATION_EXPIRED", "رزرو منقضی شد",
                    "رزرو کتاب «" + (row.getBook() != null ? row.getBook().getTitle() : "") + "» منقضی شد.");
        }
        return saved;
    }

    /** Keeps queue positions contiguous after every membership change. Caller holds the book lock on create/fulfil. */
    private void reindexQueue(Book book) {
        if (book == null || book.getId() == null) return;
        LocalDate today = LocalDate.now(clock);
        List<Reservation> active = reservationRepository.findQueueByBook(book, ReservationStatus.ACTIVE, today);
        for (int index = 0; index < active.size(); index++) {
            Reservation row = active.get(index);
            int position = index + 1;
            if (!java.util.Objects.equals(row.getQueuePosition(), position)) {
                row.setQueuePosition(position);
                reservationRepository.save(row);
            }
        }
        for (Reservation suspended : reservationRepository.findByBookAndStatusOrderByReservationDateAscIdAsc(
                book, ReservationStatus.ACTIVE)) {
            if (suspended.getSuspendedUntil() != null && suspended.getSuspendedUntil().isAfter(today)
                    && suspended.getQueuePosition() != null) {
                suspended.setQueuePosition(null);
                reservationRepository.save(suspended);
            }
        }
    }

    private void notifyReservationEvent(Reservation reservation, String type, String title, String body) {
        if (notificationService == null || reservation == null || reservation.getPerson() == null) return;
        notificationService.notifySafe(reservation.getPerson().getEmail(), type, title, body, "Reservation", reservation.getId());
    }

    private int resolveMaxReservations(Person person) {
        if (person.getMembershipPlan() != null
                && Boolean.TRUE.equals(person.getMembershipPlan().getActive())
                && person.getMembershipPlan().getMaxReservations() != null) {
            return person.getMembershipPlan().getMaxReservations();
        }
        return appSettingService.getIntOrDefault("reservation.max-active-per-person", DEFAULT_MAX_ACTIVE_RESERVATIONS);
    }

    private final java.util.concurrent.atomic.AtomicBoolean expireJobRunning = new java.util.concurrent.atomic.AtomicBoolean(false);

    /**
     *  هر روز ساعت ۲ نیمه‌شب وضعیت رزروهای منقضی را به‌روزرسانی می‌کند
     */
    @Scheduled(cron = "${app.reservation.expire-cron:0 0 2 * * *}")
    public void scheduledExpire() {
        if (!expireJobRunning.compareAndSet(false, true)) {
            log.warn("Skipping reservation-expiry job: previous run still in progress");
            return;
        }
        try {
            expireOverdueReservations();
        } catch (Exception e) {
            // Never let a scheduled failure propagate and stop future executions.
            log.error("Scheduled reservation expiry failed: {}", e.getMessage(), e);
        } finally {
            expireJobRunning.set(false);
        }
    }
}
