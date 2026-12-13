package dev.freddy.presta;

import javax.swing.SwingUtilities;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;

@SpringBootApplication
public class PrestaLab {
    public static void main(String[] args) {
        boolean desktop = java.util.Arrays.asList(args).contains("--desktop");
        var app = new SpringApplication(PrestaLab.class);
        app.setHeadless(!desktop);
        var context = app.run(args);
        if (desktop) {
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            SwingUtilities.invokeLater(() -> new EquipmentWindow(port).open());
        }
    }
}
