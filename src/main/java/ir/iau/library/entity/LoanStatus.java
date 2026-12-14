package ir.iau.library.entity;

public enum LoanStatus {
    ON_LOAN,   // در حال امانت
    RETURNED, LOST, DAMAGED, CLAIMED_RETURNED,  // بازگردانده شده
    OVERDUE    // دارای دیرکرد
}