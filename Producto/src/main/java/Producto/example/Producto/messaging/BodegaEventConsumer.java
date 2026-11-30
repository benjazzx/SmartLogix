package Producto.example.Producto.messaging;

import Producto.example.Producto.dto.BodegaActualizadaEvent;
import Producto.example.Producto.service.ProductoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

// Escucha cambios de bodega publicados por Inventario. Cuando una bodega se
// desactiva, los productos que tenían esa bodega asignada quedan sin ubicación
// y deben reasignarse manualmente a una bodega activa.
@Slf4j
@Component
@RequiredArgsConstructor
public class BodegaEventConsumer {

    private final ProductoService productoService;

    @Bean
    public Consumer<BodegaActualizadaEvent> onBodegaActualizada() {
        return event -> {
            // Validación de payload: un evento sin idBodega no es procesable; se descarta y NO va al DLQ.
            if (event == null || event.getIdBodega() == null) {
                log.warn("[Producto] Evento de bodega inválido (sin idBodega), se descarta");
                return;
            }
            try {
                if ("DESACTIVADA".equals(event.getTipoEvento())) {
                    log.info("[Producto] Bodega desactivada — idBodega={}, liberando ubicación de sus productos",
                            event.getIdBodega());
                    productoService.liberarUbicacionPorBodega(event.getIdBodega());
                }
            } catch (Exception e) {
                // Falla transitoria (BD, etc.): se relanza para que Spring Cloud Stream reintente y,
                // si persiste tras los reintentos, el mensaje vaya al Dead Letter Topic.
                log.error("[Producto] Error procesando onBodegaActualizada — idBodega={}: {}. Se reintentará; si persiste irá al DLQ.",
                        event.getIdBodega(), e.getMessage(), e);
                throw e;
            }
        };
    }
}
