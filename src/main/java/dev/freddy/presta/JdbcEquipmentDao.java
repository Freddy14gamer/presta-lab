package dev.freddy.presta;

import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcEquipmentDao implements EquipmentDao {
    private final JdbcClient db;

    JdbcEquipmentDao(JdbcClient db) { this.db = db; }

    public List<Equipment> all() {
        return db.sql("SELECT * FROM equipment ORDER BY code").query(Equipment.class).list();
    }

    public Optional<Equipment> find(String code) {
        return db.sql("SELECT * FROM equipment WHERE code=?").param(code).query(Equipment.class).optional();
    }

    public void insert(String code, String label) {
        db.sql("INSERT INTO equipment(code,label) VALUES (?,?)").params(code,label).update();
    }

    public boolean update(Equipment e) {
        return db.sql("""
                UPDATE equipment SET label=?, borrower=?, due=?, version=version+1
                WHERE code=? AND version=?
                """).param(e.label()).param(e.borrower()).param(e.due())
                .param(e.code()).param(e.version()).update() == 1;
    }

    public boolean delete(String code, long version) {
        return db.sql("DELETE FROM equipment WHERE code=? AND version=? AND borrower IS NULL")
                .params(code, version).update() == 1;
    }

    public void audit(String code, String operation, String borrower) {
        db.sql("INSERT INTO loan_event(code, operation, borrower) VALUES (?,?,?)")
                .params(code, operation, borrower).update();
    }
}
