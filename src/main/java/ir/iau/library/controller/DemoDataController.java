package ir.iau.library.controller;

import ir.iau.library.entity.Book;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.PersonRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/demo-data")
@RequiredArgsConstructor
public class DemoDataController {
    private final BookRepository bookRepository;
    private final PersonRepository personRepository;

    @PostMapping("/seed")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> seed() {
        if (bookRepository.count() == 0) {
            bookRepository.save(Book.builder().title("نمونه کتاب ۱").author("نویسنده نمونه").isbn13("9783161484100").subject("عمومی").active(true).copyCount(2).build());
        }
        if (personRepository.count() == 0) {
            personRepository.save(Person.builder().firstName("عضو").lastName("نمونه").email("demo.member@example.com").nationalId("0000000000").active(true).membershipDate(LocalDate.now()).build());
        }
        return Map.of("books", bookRepository.count(), "persons", personRepository.count());
    }
}
