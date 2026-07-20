package pe.edu.tecsup.prestamos.factory;
import org.springframework.stereotype.Component; import pe.edu.tecsup.prestamos.domain.*;
// [Patrón: Factory Method] Centraliza las variantes del texto para no duplicarlas en el servicio.
@Component public class MensajeNotificacionFactory { public String crear(Prestamo p){return switch(p.getEstado()){case REGISTRADA -> "Préstamo registrado para el ejemplar "+p.getCodigoEjemplar();case DEVUELTO -> "Devolución registrada del ejemplar "+p.getCodigoEjemplar();case RECHAZADA -> "Préstamo rechazado: "+p.getMotivoRechazo();};} }
