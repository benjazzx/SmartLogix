package Inventario.example.Inventario.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

// Evento publicado por Producto en producto-actualizado-topic. DTO tipado que
// refleja el payload del productor (Producto.dto.ProductoActualizadoEvent) para
// consumirlo con estructura clara en vez de un Map genérico.
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductoActualizadoEvent {

    private UUID productoId;
    private String nombre;
    private BigDecimal precio;
    private Integer stock;
    private String categoriaNombre;
    private String estadoNombre;
    private Boolean activo;
    private String tipoEvento;
}
