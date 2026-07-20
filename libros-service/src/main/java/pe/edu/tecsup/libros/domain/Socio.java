package pe.edu.tecsup.libros.domain;
import jakarta.persistence.*; import lombok.*; import org.hibernate.annotations.CreationTimestamp; import org.hibernate.annotations.UpdateTimestamp; import java.time.*;
@Entity @Table(name="socios") @Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Socio { @Id private String codigoSocio; private String nombre; private String email; private String telefono; private LocalDate fechaInscripcion; private boolean activo; @CreationTimestamp @Column(updatable=false) private LocalDateTime fechaCreacion; @UpdateTimestamp private LocalDateTime fechaActualizacion; }
