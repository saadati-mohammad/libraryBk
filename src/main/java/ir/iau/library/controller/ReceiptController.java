package ir.iau.library.controller;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.Payment;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.FineRepository;
import ir.iau.library.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/receipts")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReceiptController {
    private final BookLoanRepository loanRepository;
    private final FineRepository fineRepository;
    private final PaymentRepository paymentRepository;

    @GetMapping(value = "/loan/{loanId}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> loanReceipt(@PathVariable Long loanId) {
        BookLoan loan = loanRepository.findById(loanId).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Loan not found"));
        String html = "<!doctype html><html lang='fa' dir='rtl'><head><meta charset='utf-8'><title>رسید امانت</title>"
                + "<style>body{font-family:sans-serif;padding:24px} .box{border:1px solid #333;padding:16px;max-width:520px}</style></head><body>"
                + "<div class='box'><h2>رسید امانت</h2>"
                + "<p>شماره امانت: " + loan.getId() + "</p>"
                + "<p>عضو: " + (loan.getPerson()!=null?loan.getPerson().getFirstName()+" "+loan.getPerson().getLastName():"") + "</p>"
                + "<p>کتاب: " + (loan.getBook()!=null?loan.getBook().getTitle():"") + "</p>"
                + "<p>تاریخ امانت: " + loan.getLoanDate() + "</p>"
                + "<p>سررسید: " + loan.getDueDate() + "</p>"
                + "<p>وضعیت: " + loan.getStatus() + "</p>"
                + "<p>تاریخ چاپ: " + LocalDateTime.now() + "</p>"
                + "</div><script>window.print&&null</script></body></html>";
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping(value = "/payment/{paymentId}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> paymentReceipt(@PathVariable Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Payment not found"));
        Fine fine = payment.getFine();
        String html = "<!doctype html><html lang='fa' dir='rtl'><head><meta charset='utf-8'><title>رسید پرداخت</title>"
                + "<style>body{font-family:sans-serif;padding:24px} .box{border:1px solid #333;padding:16px;max-width:520px}</style></head><body>"
                + "<div class='box'><h2>رسید پرداخت</h2>"
                + "<p>شماره پرداخت: " + payment.getId() + "</p>"
                + "<p>مبلغ: " + payment.getAmount() + "</p>"
                + "<p>روش: " + payment.getMethod() + "</p>"
                + "<p>مرجع: " + (payment.getReferenceCode()==null?"":payment.getReferenceCode()) + "</p>"
                + "<p>جریمه: " + (fine!=null?fine.getId():"") + "</p>"
                + "<p>تاریخ: " + payment.getCreatedAt() + "</p>"
                + "</div></body></html>";
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html.getBytes(StandardCharsets.UTF_8));
    }
}
