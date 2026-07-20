package pe.edu.tecsup.prestamos.dto; import java.time.LocalDate; public record PrestamoRequest(String codigoEjemplar,String codigoSocio,LocalDate fechaDevolucionEsperada,String observaciones) {}
