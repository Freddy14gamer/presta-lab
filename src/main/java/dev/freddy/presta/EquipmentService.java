package dev.freddy.presta;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
class EquipmentService {
    private final EquipmentDao dao;

    EquipmentService(EquipmentDao dao) { this.dao = dao; }

    @Transactional(readOnly=true)
    public List<Equipment> all() { return dao.all(); }

    @Transactional(readOnly=true)
    public Equipment find(String code) {
        return dao.find(code).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Equipo inexistente"));
    }

    public Equipment create(String code, String label) {
        dao.insert(code, label.strip());
        return find(code);
    }

    private void check(boolean valid) {
        if (!valid) throw new ResponseStatusException(CONFLICT, "Estado o versión incompatible");
    }

    private Equipment save(Equipment updated) {
        check(dao.update(updated));
        return find(updated.code());
    }

    public Equipment rename(String code, String label, long version) {
        var e = find(code);
        check(e.version() == version);
        return save(new Equipment(code, label.strip(), e.borrower(), e.due(), version));
    }

    public Equipment lend(String code, String borrower, LocalDate due, long version) {
        if (due.isBefore(LocalDate.now(ZoneId.of("America/Lima"))))
            throw new ResponseStatusException(BAD_REQUEST, "Fecha vencida");
        var e = find(code);
        check(e.version() == version);
        check(!e.onLoan());
        var changed = save(new Equipment(code, e.label(), borrower.strip(), due, version));
        dao.audit(code, "LOAN", changed.borrower());
        return changed;
    }

    public List<Equipment> lendKit(Map<String,Long> versions, String borrower, LocalDate due) {
        // Orden uniforme para que dos kits con elementos comunes tomen los bloqueos en el mismo orden.
        var result = new ArrayList<Equipment>();
        for (var item : new TreeMap<>(versions).entrySet()) {
            result.add(lend(item.getKey(), borrower, due, item.getValue()));
        }
        return List.copyOf(result);
    }

    public Equipment receive(String code, long version) {
        var e = find(code);
        check(e.version() == version);
        check(e.onLoan());
        var changed = save(new Equipment(code, e.label(), null, null, version));
        dao.audit(code, "RETURN", e.borrower());
        return changed;
    }

    public void delete(String code, long version) {
        find(code);
        check(dao.delete(code, version));
    }
}
