package ir.iau.library.service;

import ir.iau.library.dto.BookItemDto;
import ir.iau.library.dto.WorkDto;
import ir.iau.library.entity.Book;
import ir.iau.library.entity.Work;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.WorkRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;

@Service
@Transactional
public class WorkService {

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private BookItemRepository bookItemRepository;

    public Page<WorkDto> list(String q, Pageable pageable) {
        String query = q == null ? "" : q.trim();
        Page<Work> page = query.isEmpty()
                ? workRepository.findAll(pageable)
                : workRepository.search(query, pageable);
        return page.map(this::toDto);
    }

    public WorkDto get(Long id) {
        return toDto(getEntity(id));
    }

    public Work getEntity(Long id) {
        return workRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Work not found with id " + id));
    }

    public WorkDto create(WorkDto dto) {
        Work work = new Work();
        apply(work, dto);
        Instant now = Instant.now();
        work.setCreatedAt(now);
        work.setUpdatedAt(now);
        return toDto(workRepository.save(work));
    }

    public WorkDto update(Long id, WorkDto dto) {
        Work work = getEntity(id);
        apply(work, dto);
        work.setUpdatedAt(Instant.now());
        return toDto(workRepository.save(work));
    }

    public void delete(Long id) {
        Work work = getEntity(id);
        // Detach editions first; keep editions/items/loans intact.
        for (Book book : bookRepository.findByWork_Id(id)) {
            book.setWork(null);
            bookRepository.save(book);
        }
        workRepository.delete(work);
    }

    public Page<Book> editions(Long workId, Pageable pageable) {
        getEntity(workId); // ensure exists
        return bookRepository.findByWork_Id(workId, pageable);
    }

    public java.util.List<BookItemDto> items(Long workId) {
        getEntity(workId); // ensure exists
        return bookItemRepository.findByBook_Work_IdOrderByIdAsc(workId)
                .stream().map(BookItemDto::from).toList();
    }

    private void apply(Work work, WorkDto dto) {
        String title = dto.getTitle() == null ? "" : dto.getTitle().trim();
        if (title.isEmpty()) {
            throw new IllegalArgumentException("عنوان اثر الزامی است");
        }
        if (title.length() > 255) title = title.substring(0, 255);
        work.setTitle(title);
        work.setNormalizedTitle(normalizeTitle(title));
        work.setDescription(trimToNull(dto.getDescription(), 2000));
        work.setSubject(trimToNull(dto.getSubject(), 255));
    }

    private WorkDto toDto(Work work) {
        long count = bookRepository.countByWork_Id(work.getId());
        return WorkDto.builder()
                .id(work.getId())
                .title(work.getTitle())
                .normalizedTitle(work.getNormalizedTitle())
                .description(work.getDescription())
                .subject(work.getSubject())
                .createdAt(work.getCreatedAt())
                .updatedAt(work.getUpdatedAt())
                .editionCount(count)
                .build();
    }

    public static String normalizeTitle(String title) {
        if (title == null) return "";
        return title.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static String trimToNull(String s) {
        return trimToNull(s, Integer.MAX_VALUE);
    }

    private static String trimToNull(String s, int max) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        return t.length() <= max ? t : t.substring(0, max);
    }
}
