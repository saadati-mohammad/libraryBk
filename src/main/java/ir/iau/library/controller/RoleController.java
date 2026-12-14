
package ir.iau.library.controller;
import ir.iau.library.security.PredefinedRoles;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/roles")
public class RoleController {
    @GetMapping
    public Map<String,Object> roles() {
        return Map.of("roles", PredefinedRoles.ROLES, "defaultPermissions", PredefinedRoles.DEFAULT_PERMISSIONS);
    }
}
