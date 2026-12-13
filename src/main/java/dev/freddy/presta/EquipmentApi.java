package dev.freddy.presta;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/equipment")
class EquipmentApi {
    record Create(@NotNull @Pattern(regexp="[A-Z0-9-]{1,24}") String code,
                  @NotBlank @Size(max=80) String label) {}
    record Rename(@NotBlank @Size(max=80) String label, @NotNull @PositiveOrZero Long version) {}
    record Loan(@NotBlank @Size(max=40) String borrower, @NotNull LocalDate due,
                @NotNull @PositiveOrZero Long version) {}

    record Kit(@NotBlank @Size(max=40) String borrower, @NotNull LocalDate due,
               @NotEmpty @Size(max=25) Map<@Pattern(regexp="[A-Z0-9-]{1,24}") String,
                       @NotNull @PositiveOrZero Long> versions) {}

    @PostMapping("/kit-loans")
    List<Equipment> kit(@Valid @RequestBody Kit dto) {
        return service.lendKit(dto.versions(), dto.borrower(), dto.due());
    }

    private final EquipmentService service;

    EquipmentApi(EquipmentService service) { this.service = service; }

    @GetMapping
    List<Equipment> list() { return service.all(); }

    @GetMapping("/{code}")
    Equipment get(@PathVariable String code) { return service.find(code); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Equipment create(@Valid @RequestBody Create dto) { return service.create(dto.code(), dto.label()); }

    @PutMapping("/{code}")
    Equipment rename(@PathVariable String code, @Valid @RequestBody Rename dto) {
        return service.rename(code, dto.label(), dto.version());
    }

    @PostMapping("/{code}/loans")
    Equipment lend(@PathVariable String code, @Valid @RequestBody Loan dto) {
        return service.lend(code, dto.borrower(), dto.due(), dto.version());
    }

    @DeleteMapping("/{code}/loans")
    Equipment receive(@PathVariable String code, @RequestParam long version) {
        return service.receive(code, version);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable String code, @RequestParam long version) { service.delete(code,version); }

    @ExceptionHandler(DuplicateKeyException.class)
    ProblemDetail duplicate() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Código duplicado");
    }
}
