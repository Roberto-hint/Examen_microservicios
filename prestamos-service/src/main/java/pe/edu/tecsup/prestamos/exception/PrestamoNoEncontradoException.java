package pe.edu.tecsup.prestamos.exception; public class PrestamoNoEncontradoException extends RuntimeException {public PrestamoNoEncontradoException(Long id){super("Préstamo no existe: "+id);}}
