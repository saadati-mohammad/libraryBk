package ir.iau.library.controller;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.Payment;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/receipts")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReceiptController {
    private final BookLoanRepository loanRepository;
    private final PaymentRepository paymentRepository;

    @GetMapping(value = "/loan/{loanId}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> loanReceipt(@PathVariable Long loanId) {
        BookLoan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Loan not found"));
        String memberName = loan.getPerson() == null ? "" : loan.getPerson().getFirstName() + " "
                + loan.getPerson().getLastName();
        String bookTitle = loan.getBook() == null ? "" : loan.getBook().getTitle();
        String html = "<!doctype html><html lang=\"fa\" dir=\"rtl\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>رسید امانت</title>"
                + "<style>body{font-family:sans-serif;padding:24px}.box{border:1px solid #333;"
                + "padding:16px;max-width:520px;margin:auto}@media print{body{padding:0}}</style></head><body>"
                + "<main class=\"box\"><h1>رسید امانت</h1>"
                + "<p>شماره امانت: " + loan.getId() + "</p>"
                + "<p>عضو: " + escapeHtml(memberName) + "</p>"
                + "<p>کتاب: " + escapeHtml(bookTitle) + "</p>"
                + "<p>تاریخ امانت: " + escapeHtml(String.valueOf(loan.getLoanDate())) + "</p>"
                + "<p>سررسید: " + escapeHtml(String.valueOf(loan.getDueDate())) + "</p>"
                + "<p>وضعیت: " + escapeHtml(String.valueOf(loan.getStatus())) + "</p>"
                + "<p>تاریخ چاپ: " + escapeHtml(LocalDateTime.now().toString()) + "</p>"
                + "</main></body></html>";
        return htmlResponse(html);
    }

    @GetMapping(value = "/payment/{paymentId}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> paymentReceipt(@PathVariable Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Payment not found"));
        Fine fine = payment.getFine();
        String referenceCode = payment.getReferenceCode() == null ? "" : payment.getReferenceCode();
        String html = "<!doctype html><html lang=\"fa\" dir=\"rtl\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>رسید پرداخت</title>"
                + "<style>body{font-family:sans-serif;padding:24px}.box{border:1px solid #333;"
                + "padding:16px;max-width:520px;margin:auto}@media print{body{padding:0}}</style></head><body>"
                + "<main class=\"box\"><h1>رسید پرداخت</h1>"
                + "<p>شماره پرداخت: " + payment.getId() + "</p>"
                + "<p>مبلغ: " + payment.getAmount() + "</p>"
                + "<p>ارز: " + escapeHtml(payment.getCurrency()) + "</p>"
                + "<p>روش: " + escapeHtml(payment.getMethod()) + "</p>"
                + "<p>مرجع: " + escapeHtml(referenceCode) + "</p>"
                + "<p>جریمه: " + (fine == null ? "" : fine.getId()) + "</p>"
                + "<p>تاریخ: " + escapeHtml(String.valueOf(payment.getCreatedAt())) + "</p>"
                + "</main></body></html>";
        return htmlResponse(html);
    }

    private ResponseEntity<byte[]> htmlResponse(String html) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore())
                .body(html.getBytes(StandardCharsets.UTF_8));
    }

    private static String escapeHtml(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
