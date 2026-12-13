package dev.freddy.presta;

import java.util.*;

interface EquipmentDao {
    List<Equipment> all();
    Optional<Equipment> find(String code);
    void insert(String code, String label);
    boolean update(Equipment equipment);
    boolean delete(String code, long version);
    void audit(String code, String operation, String borrower);
}
