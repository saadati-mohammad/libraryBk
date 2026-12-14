package ir.iau.library.service;

import ir.iau.library.entity.Holiday;
import ir.iau.library.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HolidayService {
    private final HolidayRepository repository;

    public List<Holiday> list() { return repository.findAll(); }

    @Transactional
    public Holiday create(Holiday h) {
        if (h.getDate() == null) throw new IllegalArgumentException("date is required");
        if (repository.existsByDate(h.getDate())) throw new IllegalStateException("Holiday already exists for date");
        return repository.save(h);
    }

    @Transactional
    public void delete(Long id) { repository.deleteById(id); }

    public LocalDate adjustDueDate(LocalDate dueDate) {
        LocalDate d = dueDate;
        int guard = 0;
        while (guard++ < 30 && (isWeekend(d) || repository.existsByDate(d))) {
            d = d.plusDays(1);
        }
        return d;
    }

    private boolean isWeekend(LocalDate d) {
        DayOfWeek w = d.getDayOfWeek();
        return w == DayOfWeek.FRIDAY; // Iran weekend (configurable later)
    }
}
