
package ir.iau.library.security;

import java.util.List;
import java.util.Map;

public final class PredefinedRoles {
    private PredefinedRoles() {}

    public static final List<String> ROLES = List.of(
            "OWNER", "ADMIN", "HEAD_LIBRARIAN", "LIBRARIAN", "CIRCULATION_CLERK", "CATALOGER", "READ_ONLY", "AUDITOR", "MEMBER"
    );

    public static final Map<String, List<String>> DEFAULT_PERMISSIONS = Map.of(
            "OWNER", List.of("*"),
            "ADMIN", List.of("catalog.edit","circulation.override","fines.waive","users.manage","settings.manage","reports.view"),
            "HEAD_LIBRARIAN", List.of("catalog.edit","circulation.override","fines.waive","reports.view"),
            "LIBRARIAN", List.of("catalog.edit","circulation.manage","reports.view"),
            "CIRCULATION_CLERK", List.of("circulation.manage"),
            "CATALOGER", List.of("catalog.edit"),
            "READ_ONLY", List.of("reports.view"),
            "AUDITOR", List.of("audit.view","reports.view"),
            "MEMBER", List.of("account.view")
    );
}
