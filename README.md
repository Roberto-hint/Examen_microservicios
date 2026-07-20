# Examen práctico - Microservicios de Biblioteca

## Pasos para abrir en IntelliJ

1. Selecciona **File > Open** y abre este directorio (o su `pom.xml`).
2. En la ventana Maven, pulsa **Reload All Maven Projects**.
3. Configura el SDK del proyecto a Java 17.
4. Crea las tres bases de datos y ejecuta las aplicaciones en el orden indicado.

## Pasos para la Bases de datos

```powershell
docker run --name libros-db -e POSTGRES_DB=librosdb -e POSTGRES_USER=libros -e POSTGRES_PASSWORD=libros123 -p 5432:5432 -d postgres:16-alpine
docker run --name prestamos-db -e POSTGRES_DB=prestamosdb -e POSTGRES_USER=prestamos -e POSTGRES_PASSWORD=prestamos123 -p 5433:5432 -d postgres:16-alpine
docker run --name notif-db -e POSTGRES_DB=notificacionesdb -e POSTGRES_USER=notif -e POSTGRES_PASSWORD=notif123 -p 5434:5432 -d postgres:16-alpine
```

## Orden de arranque

1. `EurekaServerApplication` (`http://localhost:8761`).
2. `LibrosApplication` (8081).
3. `NotificacionesApplication` (8083).
4. `PrestamosApplication` (8082).

En Eureka deben aparecer los cuatro servicios en estado `UP`. El Gateway del docente podrá usar los nombres `libros-service`, `prestamos-service` y `notificaciones-service` sin URLs codificadas.

## Prueba rápida

Primero lista los datos iniciales:

```http
GET http://localhost:8081/api/v1/libros
GET http://localhost:8081/api/v1/socios
```

Luego registra un préstamo válido:

```http
POST http://localhost:8082/api/v1/prestamos
Content-Type: application/json

{
  "codigoEjemplar": "BIB-0001",
  "codigoSocio": "S001",
  "fechaDevolucionEsperada": "2026-07-20",
  "observaciones": "Préstamo de prueba"
}
