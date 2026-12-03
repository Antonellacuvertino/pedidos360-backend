package cl.pedidos360.pedidos;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MisPedidosController {
    private final PedidoRepository pedidos;
    private final WebpayCheckoutRepository webpay;
    private final ObjectMapper mapper;

    MisPedidosController(PedidoRepository pedidos, WebpayCheckoutRepository webpay, ObjectMapper mapper) {
        this.pedidos = pedidos;
        this.webpay = webpay;
        this.mapper = mapper;
    }

    @GetMapping("/pedidos/mios")
    @PreAuthorize("hasAuthority('SCOPE_pedidos.read')")
    public ResponseEntity<List<Pedido>> listar(@AuthenticationPrincipal Jwt jwt) {
        String owner = PedidoIdentity.owner(jwt);
        var webpayEvents = new HashSet<UUID>();
        // Older Webpay orders can be identified by the events in the owner's verified receipt.
        for (var checkout : webpay.findTop30ByOwnerAndStatusOrderByCreatedAtDesc(owner, "PEDIDO_RECIBIDO")) {
            if (checkout.receiptJson == null) continue;
            try {
                var receipt = mapper.readValue(checkout.receiptJson, WebpayCheckoutService.Recibo.class);
                receipt.lineas().forEach(line -> webpayEvents.add(line.eventoId()));
            } catch (JsonProcessingException error) {
                LoggerFactory.getLogger(getClass()).warn("Comprobante Webpay no legible. orden={}", checkout.buyOrder);
            }
        }
        var page = PageRequest.of(0, 30);
        var entries = webpayEvents.isEmpty() ? pedidos.findByCuentaOwnerOrderByIdDesc(owner, page)
                : pedidos.historialConWebpay(owner, webpayEvents, page);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(entries);
    }
}
