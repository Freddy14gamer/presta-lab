# PrestaLab | Préstamo de equipos y kits

Una práctica requiere una laptop y un proyector. Mientras un encargado selecciona ambos equipos, otro presta el proyector. PrestaLab cancela el préstamo completo y conserva la laptop disponible para otra solicitud.

**Java 27 · Swing · Spring Boot 4.2 · REST · DAO · JDBC · H2 / PostgreSQL · JUnit**

## Probar en dos minutos

Necesitas un JDK 27 y Maven 3.9. Desde la raíz del repositorio ejecuta lo siguiente.

```sh
mvn verify
java -jar target/presta-lab.jar --desktop
```

1. Pulsa **Agregar** y crea los equipos `LAP-01` y `PRO-01`.
2. Selecciona ambas filas y pulsa **Prestar**. Usa un identificador ficticio como `GR-8` y una fecha futura.
3. Intenta eliminar un equipo prestado. La API rechaza el cambio con 409.
4. Selecciona un equipo y pulsa **Devolver**. Ya puedes editarlo o eliminarlo.

La aplicación guarda los datos en `data/`. El cliente de escritorio y la API se inician juntos y se comunican por HTTP local. Para iniciar solo la API, omite `--desktop`. El puerto predeterminado es 8083. Para elegir un puerto libre automáticamente en el escritorio, añade `--server.port=0`.

## API

Ruta base `http://127.0.0.1:8083/api/equipment`. Envía JSON con `Content-Type: application/json`.

| Método | Ruta relativa | Operación |
| --- | --- | --- |
| GET | raíz o `/{code}` | Lista o consulta por código |
| POST | raíz | Crea con `code` y `label` |
| PUT | `/{code}` | Actualiza `label` con la última `version` |
| DELETE | `/{code}?version=0` | Elimina solo si está disponible |
| POST | `/{code}/loans` | Presta con `borrower`, `due` y `version` |
| POST | `/kit-loans` | Presta de 1 a 25 equipos en una transacción |
| DELETE | `/{code}/loans?version=1` | Registra la devolución |

La versión empieza en cero y cambia en cada modificación. Una solicitud inválida devuelve 400, un código inexistente 404 y un conflicto 409. Si cambió el estado, vuelve a consultar antes de reintentar.

```sh
api=http://127.0.0.1:8083/api/equipment
curl -i "$api" -H 'Content-Type: application/json' -d '{"code":"CAM-1","label":"Cámara"}'
curl -i "$api" -H 'Content-Type: application/json' -d '{"code":"TRI-1","label":"Trípode"}'
curl -i "$api/kit-loans" -H 'Content-Type: application/json' \
  -d '{"borrower":"GR-8","due":"2099-01-15","versions":{"CAM-1":0,"TRI-1":0}}'
curl "$api"
```

## Arquitectura y pruebas

```mermaid
flowchart LR
    A[Swing] --> B[Cliente HTTP]
    B --> C[Controlador REST]
    C --> D[Servicio transaccional]
    D --> E[EquipmentDao]
    E --> F[JdbcEquipmentDao]
    F --> G[(H2 o PostgreSQL)]
```

- [Interfaz](src/main/java/dev/freddy/presta/EquipmentWindow.java) con llamadas de red en segundo plano. La tabla ordenable conserva la identidad de las filas seleccionadas.
- [Controlador](src/main/java/dev/freddy/presta/EquipmentApi.java) con DTO de entrada y Bean Validation.
- [Servicio](src/main/java/dev/freddy/presta/EquipmentService.java) con transacciones y orden estable de los códigos en un kit para reducir bloqueos cruzados.
- [DAO JDBC](src/main/java/dev/freddy/presta/JdbcEquipmentDao.java) con consultas parametrizadas y control de concurrencia optimista mediante `WHERE code=? AND version=?`.
- [Pruebas de integración](src/test/java/dev/freddy/presta/EquipmentApiTest.java) con servidor en puerto aleatorio, H2 en memoria y cliente HTTP real. Cubren CRUD, doble préstamo, fechas, validación, kits y reversión del historial.

## PostgreSQL opcional

Usa una base vacía de demostración. Define `SPRING_DATASOURCE_URL` con una URL JDBC de PostgreSQL, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`. El [esquema SQL](src/main/resources/schema.sql) se crea al iniciar. Se verificaron préstamos, conflictos, devoluciones y bajas en PostgreSQL 18.7.

Para levantar una base con Docker Compose, define primero la contraseña en el entorno, ejecuta `docker compose up -d --wait` y usa `jdbc:postgresql://127.0.0.1:55432/prestalab` con el usuario `prestador`. Al finalizar ejecuta `docker compose down`. El volumen conserva los datos. La plantilla de pruebas para GitHub Actions está en [docs/tests.yml](docs/tests.yml).

## Situación real y alcance

La [PUCP](https://dti.pucp.edu.pe/soporte-de-ambientes-tecnol%C3%B3gicos/alum-soporte-ambientes-tecnol%C3%B3gicos/pr%C3%A9stamo-de-laptops) documenta préstamos de laptops con horarios de devolución. [Snipe-IT](https://snipe-it.readme.io/docs/getting-started) registra entregas y retornos de activos. Esta implementación explora la entrega indivisible de un kit que el encargado arma sobre la marcha y permite devolver sus componentes por separado.

Demostración para un laboratorio local. Usa vencimientos por fecha de Lima y registra movimientos con el identificador del responsable. Eliminar un equipo conserva esos movimientos. Usa códigos ficticios y evita reutilizar identificadores. Para operar con datos reales en red faltarían autenticación, roles, retención de datos y migraciones de esquema.
