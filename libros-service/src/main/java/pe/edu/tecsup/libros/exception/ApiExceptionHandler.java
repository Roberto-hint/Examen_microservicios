package pe.edu.tecsup.libros.exception;
import org.springframework.http.*; import org.springframework.web.bind.annotation.*; import java.time.LocalDateTime;
@RestControllerAdvice public class ApiExceptionHandler { @ExceptionHandler({EjemplarNoEncontradoException.class,SocioNoEncontradoException.class}) @ResponseStatus(HttpStatus.NOT_FOUND) public ErrorResponse noEncontrado(RuntimeException e){return new ErrorResponse(LocalDateTime.now(),404,e.getMessage());} public record ErrorResponse(LocalDateTime fecha,int status,String mensaje){} }
