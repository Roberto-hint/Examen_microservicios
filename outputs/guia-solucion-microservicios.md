# Guía de solución y sustentación - Examen de Microservicios

## 1. Qué se construye

Cuatro aplicaciones Spring Boot con Java 17:

| Aplicación | Nombre Eureka | Puerto | Responsabilidad |
|---|---:|---:|---|
| `eureka-server` | `eureka-server` | 8761 | Registro y descubrimiento |
| `libros-service` | `libros-service` | 8081 | Catálogos de ejemplares y socios |
| `prestamos-service` | `prestamos-service` | 8082 | Orquesta el préstamo y la devolución |
| `notificaciones-service` | `notificaciones-service` | 8083 | Simula y registra notificaciones |

El Gateway no se crea. Debe poder enrutar, sin cambios, las rutas `/api/v1/libros/**`, `/api/v1/socios/**`, `/api/v1/prestamos/**` y `/api/v1/notificaciones/**` por los nombres anteriores.

## 2. Orden correcto de implementación

1. Crear `eureka-server`, con `@EnableEurekaServer`, y dejarlo en `:8761`.
2. Crear los tres servicios de negocio como clientes Eureka y verificar que aparezcan `UP`.
3. Configurar una base PostgreSQL por servicio: `librosdb`, `prestamosdb` y `notificacionesdb`.
4. Implementar primero libros y socios, incluidos sus errores 404 tipados y el sembrado inicial.
5. Implementar notificaciones.
6. Implementar préstamos: primero rechazos, después caso exitoso y devolución.
7. Añadir Factory Method, Builder manual, tests y documentación.

## 3. Configuración esencial

En los tres servicios de negocio se usa `spring-cloud-starter-netflix-eureka-client`, Spring Web, Spring Data JPA, PostgreSQL y Validation. En `prestamos-service` también se agrega `spring-cloud-starter-loadbalancer`.

`application.yml` de ejemplo para `libros-service`:

```yaml
server:
  port: 8081
spring:
  application:
    name: libros-service
  datasource:
    url: jdbc:postgresql://localhost:5432/librosdb
    username: libros
    password: libros123
  jpa:
    hibernate:
      ddl-auto: update
    open-in-view: false
eureka:
  client:
    service-url:
      defaultZone: http://localhost:8761/eureka/
```

Para préstamos cambia a `8082`, `prestamos-service`, puerto PostgreSQL `5433` y credenciales `prestamos/prestamos123`. Para notificaciones usa `8083`, `notificaciones-service`, puerto `5434` y `notif/notif123`.

En Eureka se desactiva su registro como cliente:

```yaml
server:
  port: 8761
spring:
  application:
    name: eureka-server
eureka:
  client:
    register-with-eureka: false
    fetch-registry: false
```

## 4. Modelo persistente

`Ejemplar` y `Socio` tienen claves naturales: `codigoEjemplar` y `codigoSocio`; no se usa `@GeneratedValue`. `Prestamo` y `Notificacion` sí usan `IDENTITY`.

Para todas las entidades se activan los campos de auditoría con:

```java
@CreationTimestamp
@Column(updatable = false)
private LocalDateTime fechaCreacion;

@UpdateTimestamp
private LocalDateTime fechaActualizacion;
```

No se deben rellenar estos campos desde el controlador ni desde el DTO: Hibernate los completa al insertar/actualizar.

Al iniciar `libros-service`, un `CommandLineRunner` debe insertar al menos estos datos si la base está vacía:

| Tipo | Código | Estado |
|---|---|---|
| Ejemplar | `BIB-0001` | disponible |
| Ejemplar | `BIB-0002` | no disponible |
| Ejemplar | `BIB-0003` | disponible |
| Socio | `S001` | activo |
| Socio | `S002` | inactivo |

## 5. Comunicación sin URLs quemadas

En `prestamos-service`, esta configuración es obligatoria:

```java
@Configuration
public class RestClientConfig {
    @Bean
    @LoadBalanced
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
```

Las llamadas se hacen mediante los nombres registrados en Eureka, nunca por `localhost`:

```java
SocioDto socio = restClient.get()
    .uri("http://libros-service/api/v1/socios/{codigo}", codigoSocio)
    .retrieve().body(SocioDto.class);

EjemplarDto ejemplar = restClient.get()
    .uri("http://libros-service/api/v1/libros/{codigo}", codigoEjemplar)
    .retrieve().body(EjemplarDto.class);
```

Luego se actualiza la disponibilidad usando `PATCH /api/v1/libros/{codigo}/disponibilidad` y se envía el aviso a `http://notificaciones-service/api/v1/notificaciones`.

## 6. Algoritmo del préstamo (la parte que debes sustentar)

```text
recibir solicitud
  -> consultar socio por nombre de servicio
  -> si da 404: guardar RECHAZADA, "Socio no existe"
  -> si está inactivo: guardar RECHAZADA, "Socio inactivo"
  -> consultar ejemplar por nombre de servicio
  -> si da 404: guardar RECHAZADA, "Ejemplar no existe"
  -> si no disponible: guardar RECHAZADA, "No disponible"
  -> marcar ejemplar no disponible (PATCH)
  -> guardar préstamo REGISTRADA
  -> crear y enviar notificación
  -> responder el préstamo
```

La regla importante es que un rechazo es un resultado válido de negocio. Por eso se persiste con estado `RECHAZADA` y se devuelve `200 OK`; no se deja que un `404` remoto o un fallo de conexión se transforme en un `500`.

Pseudocódigo del servicio:

```java
public PrestamoResponse registrar(PrestamoRequest request) {
  try {
    var socio = librosClient.buscarSocio(request.codigoSocio());
    if (!socio.activo()) return rechazar(request, "Socio inactivo");

    var libro = librosClient.buscarEjemplar(request.codigoEjemplar());
    if (!libro.disponible()) return rechazar(request, "No disponible");

    librosClient.cambiarDisponibilidad(libro.codigoEjemplar(), false);
    Prestamo p = repositorio.save(registrado(request));
    notificacionesClient.enviar(factory.crearRegistrada(p, socio));
    return PrestamoResponse.builder().prestamo(p).mensaje("Préstamo registrado").build();
  } catch (SocioNoEncontradoRemotoException e) {
    return rechazar(request, "Socio no existe");
  } catch (EjemplarNoEncontradoRemotoException e) {
    return rechazar(request, "Ejemplar no existe");
  } catch (RestClientException e) {
    return rechazar(request, "Servicio de libros no disponible");
  }
}
```

Para diferenciar los dos `404`, el cliente puede lanzar excepciones específicas usando `onStatus` en `RestClient`, o recibir primero el recurso y traducir el error según la llamada realizada.

## 7. Devolución

1. Buscar el préstamo por id; si no existe, responder 404 tipado.
2. Si su estado ya es `DEVUELTO`, responder `409 Conflict` (excepción `PrestamoYaDevueltoException`).
3. Cambiar estado a `DEVUELTO` y asignar `fechaDevolucionReal = now()`.
4. Guardar el préstamo.
5. Llamar al PATCH de libros con `disponible=true`.
6. Crear una notificación de devolución y devolver la respuesta con Builder.

El orden puede ser persistir antes o después del PATCH, pero debes explicarlo con honestidad: al no exigirse transacción distribuida, se controla el fallo con manejo de errores; no se finge que los tres servicios comparten una transacción ACID.

## 8. Patrones obligatorios

Factory Method manual:

```java
// [Patrón: Factory Method]
@Component
public class MensajeNotificacionFactory {
  public String crear(EstadoPrestamo estado, Prestamo p) {
    return switch (estado) {
      case REGISTRADA -> "Préstamo registrado: " + p.getCodigoEjemplar();
      case DEVUELTO -> "Devolución registrada: " + p.getCodigoEjemplar();
      case RECHAZADA -> "Préstamo rechazado: " + p.getMotivoRechazo();
    };
  }
}
```

Builder manual para la respuesta:

```java
// [Patrón: Builder]
public final class PrestamoResponse {
  private final Long id;
  private final String estado;
  private final String motivoRechazo;
  private final String mensaje;
  private PrestamoResponse(Builder b) { id=b.id; estado=b.estado; motivoRechazo=b.motivoRechazo; mensaje=b.mensaje; }
  public static Builder builder() { return new Builder(); }
  public static final class Builder {
    private Long id; private String estado; private String motivoRechazo; private String mensaje;
    public Builder id(Long v) { id=v; return this; }
    public Builder estado(String v) { estado=v; return this; }
    public Builder motivoRechazo(String v) { motivoRechazo=v; return this; }
    public Builder mensaje(String v) { mensaje=v; return this; }
    public PrestamoResponse build() { return new PrestamoResponse(this); }
  }
}
```

Justificación README: la fábrica concentra las variantes de mensaje y evita duplicar condicionales/concatenaciones en préstamo y devolución; Builder permite construir una respuesta inmutable con campos opcionales distintos para registrado, rechazado y devuelto.

## 9. Seis pruebas mínimas

1. `LibroServiceTest`: ejemplar existente.
2. `LibroServiceTest`: inexistente lanza `EjemplarNoEncontradoException`.
3. `PrestamoServiceTest`: socio activo + libro disponible produce `REGISTRADA`, PATCH `false` y notificación.
4. `PrestamoServiceTest`: libro no disponible produce `RECHAZADA / No disponible` y no invoca notificaciones.
5. `PrestamoServiceTest`: socio inactivo produce `RECHAZADA / Socio inactivo`.
6. `PrestamoServiceTest`: 404 de ejemplar produce `RECHAZADA / Ejemplar no existe`.
7. `PrestamoServiceTest`: devolución exitosa marca el libro disponible.
8. `PrestamoServiceTest`: segunda devolución lanza `PrestamoYaDevueltoException`.
9. `MensajeNotificacionFactoryTest`: prueba pura de cada texto.

En los tests de `PrestamoService`, se mockean repositorio, `LibrosClient`, `NotificacionesClient` y, cuando aplique, el factory; se verifica con `verify(...)` que no se notifica en los rechazos.

## 10. Guion de sustentación (5 minutos)

1. Mostrar Eureka: los cuatro servicios están `UP`.
2. Mostrar que `prestamos-service` usa `@LoadBalanced` y `http://libros-service`, no una URL `localhost`.
3. Ejecutar préstamo con `BIB-0001` y `S001`: responderá `REGISTRADA`, el libro quedará en `false` y habrá una notificación.
4. Repetirlo: responderá `RECHAZADA / No disponible` y no habrá una segunda notificación.
5. Devolver el primer préstamo: pasa a `DEVUELTO` y el libro vuelve a estar disponible.
6. Si preguntan qué ocurre al apagar libros-service: el `RestClientException` se captura, se persiste un préstamo rechazado con motivo de indisponibilidad y no se devuelve un 500 no controlado.

## 11. Lista final de entrega

- [ ] Nombres, puertos y rutas exactos.
- [ ] Tres bases PostgreSQL separadas y auditoría automática.
- [ ] Datos iniciales requeridos.
- [ ] Manejo tipado de 404 y `409` para devolución duplicada.
- [ ] `@LoadBalanced` y cero URLs/IP quemadas.
- [ ] Factory Method + Builder manual, comentarios y justificación README.
- [ ] Al menos seis tests JUnit 5/Mockito.
- [ ] Colección Postman con los nueve escenarios.
- [ ] SonarCloud en los tres servicios, badge y enlace en README.
