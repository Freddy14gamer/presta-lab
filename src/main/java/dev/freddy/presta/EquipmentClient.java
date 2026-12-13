package dev.freddy.presta;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import tools.jackson.databind.json.JsonMapper;

class EquipmentClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final JsonMapper mapper = new JsonMapper();
    private final String base;

    EquipmentClient(int port) { base = "http://127.0.0.1:" + port + "/api/equipment"; }

    HttpResponse<String> request(String method, String path, Object data) throws Exception {
        var body = data == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(data));
        var request = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(10))
                .header("Content-Type","application/json").method(method,body).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    Equipment[] execute(String method, String path, Object data) throws Exception {
        var response = request(method, path, data);
        if (response.statusCode() >= 400) {
            throw new IOException(switch (response.statusCode()) {
                case 409 -> "Código duplicado o estado incompatible. Actualiza la lista.";
                case 400 -> "Verifica código, nombre y fecha (AAAA-MM-DD).";
                case 404 -> "El equipo ya no existe. Actualiza la lista.";
                default -> "Error del servidor. HTTP " + response.statusCode();
            });
        }
        if (!method.equals("GET")) response = request("GET", "", null);
        if (response.statusCode() != 200) throw new IOException("Actualiza para ver los cambios");
        return mapper.readValue(response.body(), Equipment[].class);
    }
}
