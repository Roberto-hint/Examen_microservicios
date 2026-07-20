package pe.edu.tecsup.libros.domain;
import jakarta.persistence.*; import lombok.*; import org.hibernate.annotations.CreationTimestamp; import org.hibernate.annotations.UpdateTimestamp; import java.time.*;
@Entity @Table(name="ejemplares") @Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Ejemplar { @Id private String codigoEjemplar; private String titulo; private String autor; private String isbn; private Integer anioPublicacion; private boolean disponible; @CreationTimestamp @Column(updatable=false) private LocalDateTime fechaCreacion; @UpdateTimestamp private LocalDateTime fechaActualizacion; }
