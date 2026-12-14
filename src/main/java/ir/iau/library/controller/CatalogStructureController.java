
package ir.iau.library.controller;

import ir.iau.library.entity.*;
import ir.iau.library.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogStructureController {
    private final AuthorRepository authorRepository;
    private final PublisherEntityRepository publisherRepository;
    private final SubjectEntityRepository subjectRepository;
    private final BookContributorRepository contributorRepository;
    private final BookSubjectRepository bookSubjectRepository;
    private final BookRepository bookRepository;

    @GetMapping("/authors")
    public List<Author> authors(@RequestParam(required=false) String q) {
        return (q==null||q.isBlank()) ? authorRepository.findAll() : authorRepository.findByNameContainingIgnoreCase(q.trim());
    }
    @PostMapping("/authors") @ResponseStatus(HttpStatus.CREATED)
    public Author createAuthor(@RequestBody Author a){ a.setId(null); return authorRepository.save(a); }

    @GetMapping("/publishers")
    public List<PublisherEntity> publishers(){ return publisherRepository.findAll(); }
    @PostMapping("/publishers") @ResponseStatus(HttpStatus.CREATED)
    public PublisherEntity createPublisher(@RequestBody PublisherEntity p){ p.setId(null); return publisherRepository.save(p); }

    @GetMapping("/subjects")
    public List<SubjectEntity> subjects(@RequestParam(required=false) String q) {
        return (q==null||q.isBlank()) ? subjectRepository.findAll() : subjectRepository.findByNameContainingIgnoreCase(q.trim());
    }
    @PostMapping("/subjects") @ResponseStatus(HttpStatus.CREATED)
    public SubjectEntity createSubject(@RequestBody SubjectEntity s){ s.setId(null); return subjectRepository.save(s); }

    @GetMapping("/books/{bookId}/contributors")
    public List<BookContributor> contributors(@PathVariable Long bookId){ return contributorRepository.findByBookId(bookId); }
    @PostMapping("/books/{bookId}/contributors") @ResponseStatus(HttpStatus.CREATED)
    public BookContributor addContributor(@PathVariable Long bookId, @RequestBody java.util.Map<String,Object> body){
        Book book = bookRepository.findById(bookId).orElseThrow();
        Author author = authorRepository.findById(Long.valueOf(String.valueOf(body.get("authorId")))).orElseThrow();
        BookContributor c = BookContributor.builder().book(book).author(author)
                .role(String.valueOf(body.getOrDefault("role","AUTHOR")))
                .order(body.get("order")==null?null:Integer.valueOf(String.valueOf(body.get("order")))).build();
        return contributorRepository.save(c);
    }

    @GetMapping("/books/{bookId}/subjects")
    public List<BookSubject> bookSubjects(@PathVariable Long bookId){ return bookSubjectRepository.findByBookId(bookId); }
    @PostMapping("/books/{bookId}/subjects") @ResponseStatus(HttpStatus.CREATED)
    public BookSubject addSubject(@PathVariable Long bookId, @RequestBody java.util.Map<String,Object> body){
        Book book = bookRepository.findById(bookId).orElseThrow();
        SubjectEntity subject = subjectRepository.findById(Long.valueOf(String.valueOf(body.get("subjectId")))).orElseThrow();
        return bookSubjectRepository.save(BookSubject.builder().book(book).subject(subject).build());
    }
}
