package dev.freddy.presta;

import java.awt.*;
import java.time.*;
import java.util.Map;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

class EquipmentWindow {
    private final EquipmentClient client;
    private final JFrame window = new JFrame("PrestaLab · Control de equipos");
    private final JLabel message = new JLabel("Cargando…");
    private final JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Código","Equipo","Estado","Responsable","Vencimiento"},0) {
        @Override public boolean isCellEditable(int row,int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private Equipment[] data = {};
    private final ZoneId zone = ZoneId.of("America/Lima");

    EquipmentWindow(int port) { client = new EquipmentClient(port); }

    void open() {
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(32);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        for (String action : new String[]{"Actualizar","Agregar","Editar","Prestar","Devolver","Eliminar"}) {
            JButton button = new JButton(action);
            button.addActionListener(event -> handle(action));
            bar.add(button);
        }
        var root = new JPanel(new BorderLayout(8,12));
        root.setBorder(BorderFactory.createEmptyBorder(18,18,18,18));
        root.add(bar,BorderLayout.NORTH);
        root.add(new JScrollPane(table));
        root.add(message,BorderLayout.SOUTH);
        window.setContentPane(root);
        window.setSize(900,500);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        handle("Actualizar");
    }

    private String ask(String prompt, String initial) {
        return JOptionPane.showInputDialog(window,prompt,initial);
    }

    private void handle(String action) {
        if (action.equals("Actualizar")) { load("GET","",null); return; }
        if (action.equals("Agregar")) {
            String code = ask("Código (A-Z, 0-9 y guion)", "");
            if (code == null) return;
            String label = ask("Nombre del equipo", "");
            if (label != null) load("POST","", Map.of("code",code.strip(),"label",label));
            return;
        }
        int row = table.getSelectedRow();
        if (row < 0) { message.setText("Selecciona un equipo."); return; }
        var e = data[table.convertRowIndexToModel(row)];
        if (table.getSelectedRowCount() > 1 && !action.equals("Prestar")) {
            message.setText("Solo se puede seleccionar más de un equipo al prestar un kit.");
            return;
        }
        String path = "/" + e.code();
        String version = "?version=" + e.version();
        switch (action) {
            case "Editar" -> {
                String label = ask("Nombre del equipo", e.label());
                if (label != null) load("PUT",path,Map.of("label",label,"version",e.version()));
            }
            case "Prestar" -> {
                String borrower = ask("Código de responsable", "");
                if (borrower == null) return;
                String due = ask("Devolver hasta (AAAA-MM-DD)", LocalDate.now(zone).plusDays(7).toString());
                if (due == null) return;
                var versions = new java.util.TreeMap<String,Long>();
                for (int selected : table.getSelectedRows()) {
                    var item = data[table.convertRowIndexToModel(selected)];
                    versions.put(item.code(),item.version());
                }
                load("POST","/kit-loans",Map.of("borrower",borrower,"due",due,"versions",versions));
            }
            case "Devolver" -> load("DELETE",path + "/loans" + version,null);
            case "Eliminar" -> {
                if (JOptionPane.showConfirmDialog(window,"¿Eliminar " + e.code() + "?",
                        "Confirmar",JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
                    load("DELETE",path + version,null);
            }
        }
    }

    private void load(String method, String path, Object body) {
        for (Component c : bar.getComponents()) c.setEnabled(false);
        message.setText("Consultando el servicio local…");
        new SwingWorker<Equipment[],Void>() {
            protected Equipment[] doInBackground() throws Exception { return client.execute(method,path,body); }
            protected void done() {
                try {
                    data = get();
                    model.setRowCount(0);
                    for (var e : data) {
                        String state = !e.onLoan() ? "Disponible" :
                                e.due().isBefore(LocalDate.now(zone)) ? "Vencido" : "Prestado";
                        model.addRow(new Object[]{e.code(),e.label(),state,e.borrower(),e.due()});
                    }
                    message.setText(data.length + " equipos · Selecciona varias filas para prestar un kit (máximo 25).");
                } catch (Exception ex) {
                    message.setText(ex.getCause() == null ? ex.toString() : ex.getCause().getMessage());
                } finally {
                    for (Component c : bar.getComponents()) c.setEnabled(true);
                }
            }
        }.execute();
    }
}
