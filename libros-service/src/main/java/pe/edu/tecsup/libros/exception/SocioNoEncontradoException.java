package pe.edu.tecsup.libros.exception; public class SocioNoEncontradoException extends RuntimeException { public SocioNoEncontradoException(String codigo){super("Socio no existe: "+codigo);} }
