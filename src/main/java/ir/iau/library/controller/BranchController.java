
package ir.iau.library.controller;
import ir.iau.library.entity.*;
import ir.iau.library.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/admin/branches")
@RequiredArgsConstructor
public class BranchController {
    private final LibraryBranchRepository branchRepo;
    private final ShelfLocationRepository locationRepo;

    @GetMapping public List<LibraryBranch> branches(){ return branchRepo.findAll(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public LibraryBranch create(@RequestBody LibraryBranch b){ b.setId(null); if (b.getActive()==null) b.setActive(true); return branchRepo.save(b); }
    @GetMapping("/{id}/locations") public List<ShelfLocation> locations(@PathVariable Long id){ return locationRepo.findByBranchId(id); }
    @PostMapping("/{id}/locations") @ResponseStatus(HttpStatus.CREATED)
    public ShelfLocation createLocation(@PathVariable Long id, @RequestBody ShelfLocation loc){
        LibraryBranch b = branchRepo.findById(id).orElseThrow();
        loc.setId(null); loc.setBranch(b); return locationRepo.save(loc);
    }
}
