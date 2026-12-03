package cl.pedidos360.pedidos;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
class WebpayCheckoutService {
    private static final String PENDING = "PENDIENTE";
    private static final String AUTHORIZED = "AUTORIZADO";
    private static final String DISPATCHING = "PUBLICANDO_PEDIDO";
    private final WebpayClient webpay;
    private final WebpayCheckoutRepository repository;
    private final TransactionTemplate transaction;
    private final ObjectMapper mapper;
    private final PedidoPublisher publisher;
    private final RestClient catalog;
    private final RestClient customers;
    private final String returnUrl;
    private final String frontendUrl;
    private final List<String> origins;

    WebpayCheckoutService(WebpayClient webpay, WebpayCheckoutRepository repository,
            PlatformTransactionManager manager, ObjectMapper mapper, PedidoPublisher publisher,
            RestClient.Builder builder, @Value("${pedidos360.productos-url}") String productos,
            @Value("${pedidos360.clientes-url}") String clientes,
            @Value("${pedidos360.webpay.return-url}") String returnUrl,
            @Value("${pedidos360.webpay.frontend-url}") String frontendUrl,
            @Value("${pedidos360.security.allowed-origins}") String allowedOrigins) {
        this.webpay = webpay;
        this.repository = repository;
        this.transaction = new TransactionTemplate(manager);
        this.mapper = mapper;
        this.publisher = publisher;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(4));
        this.catalog = builder.clone().baseUrl(productos).requestFactory(factory).build();
        this.customers = builder.clone().baseUrl(clientes).requestFactory(factory).build();
        this.returnUrl = returnUrl;
        this.frontendUrl = frontendUrl;
        this.origins = Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList();
    }

    Inicio start(WebpayController.Solicitud request, Jwt jwt, String origin) {
        checkEnabled();
        var basket = quote(request, jwt.getTokenValue());
        var total = basket.lineas().stream().map(line -> line.precioUnitario().multiply(BigDecimal.valueOf(line.cantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.stripTrailingZeros().scale() > 0 || total.signum() <= 0 || total.compareTo(BigDecimal.valueOf(50_000_000)) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Monto de prueba invalido");
        }
        var id = UUID.randomUUID();
        String order = "P360" + id.toString().replace("-", "").substring(0, 20);
        var created = webpay.create(order, id.toString(), total.intValueExact(), returnUrl);
        var selectedOrigin = origin != null && origins.contains(origin) && origin.startsWith("https://") ? origin : frontendUrl;
        repository.save(new WebpayCheckout(id, owner(jwt), digest(created.token()), order, total.intValueExact(),
                selectedOrigin, json(basket)));
        return new Inicio(id, created.url(), created.token());
    }

    String returnFromWebpay(String token, String cancelledToken) {
        checkEnabled();
        boolean cancel = !WebpayClient.validToken(token);
        String candidate = cancel ? cancelledToken : token;
        if (!WebpayClient.validToken(candidate)) return redirect(frontendUrl, "sin-retorno");

        WebpayCheckout checkout = transaction.execute(tx -> {
            var found = repository.findByTokenHash(digest(candidate)).orElse(null);
            if (found == null || !PENDING.equals(found.status)) return found;
            if (cancel) {
                found.status = "ANULADO";
            } else {
                var result = webpay.confirm(candidate);
                found.status = verified(result, found)
                        ? (approved(result) ? AUTHORIZED : "RECHAZADO") : "NO_VERIFICADO";
            }
            return found;
        });
        if (checkout == null) return redirect(frontendUrl, "sin-retorno");
        if (AUTHORIZED.equals(checkout.status)) dispatch(checkout.id);
        return redirect(checkout.origin, checkout.id.toString());
    }

    Estado status(UUID id, Jwt jwt) {
        checkEnabled();
        var checkout = repository.findByIdAndOwner(id, owner(jwt))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var receipt = checkout.receiptJson == null ? null : read(checkout.receiptJson, Recibo.class);
        return new Estado(checkout.status, checkout.buyOrder, checkout.amount, receipt);
    }

    private void dispatch(UUID id) {
        // Claim dispatch in PostgreSQL before publishing; a repeated return cannot dispatch it again.
        var checkout = transaction.execute(tx -> repository.findByIdAndStatus(id, AUTHORIZED).map(row -> {
            row.status = DISPATCHING;
            return row;
        }).orElse(null));
        if (checkout == null) return;
        Recibo receipt;
        try {
            var basket = read(checkout.basketJson, Cesta.class);
            var lines = basket.lineas().stream().map(line -> {
                var accepted = publisher.publicar(new NuevoPedidoRequest(basket.clienteId(), line.productoId(),
                        line.cantidad(), line.precioUnitario().multiply(BigDecimal.valueOf(line.cantidad())),
                        EstadoPedido.RECIBIDO, basket.email()));
                return new LineaRecibo(line.productoId(), line.producto(), line.cantidad(), line.precioUnitario(),
                        accepted.eventoId());
            }).toList();
            receipt = new Recibo(Instant.now(), basket.cliente(), lines, checkout.amount);
        } catch (RuntimeException error) {
            LoggerFactory.getLogger(getClass()).error("Pedido Webpay requiere revision. orden={}", checkout.buyOrder);
            checkout.status = "PAGO_CONFIRMADO_PEDIDO_PENDIENTE";
            repository.save(checkout);
            return;
        }
        checkout.status = "PEDIDO_RECIBIDO";
        checkout.receiptJson = json(receipt);
        repository.save(checkout);
    }

    static boolean verified(WebpayClient.Result result, WebpayCheckout checkout) {
        return result != null && checkout.buyOrder.equals(result.buyOrder()) && checkout.id.toString().equals(result.sessionId())
                && result.amount() != null && BigDecimal.valueOf(checkout.amount).compareTo(result.amount()) == 0;
    }

    static boolean approved(WebpayClient.Result result) {
        return "AUTHORIZED".equals(result.status()) && Integer.valueOf(0).equals(result.responseCode());
    }

    private Cesta quote(WebpayController.Solicitud request, String token) {
        try {
            var products = catalog.get().uri("/productos").headers(h -> h.setBearerAuth(token))
                    .retrieve().body(Producto[].class);
            var clients = customers.get().uri("/clientes").headers(h -> h.setBearerAuth(token))
                    .retrieve().body(Cliente[].class);
            if (clients == null || products == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            var customer = Arrays.stream(clients).filter(c -> c.id().equals(request.clienteId())).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cliente no encontrado"));
            var seen = new HashSet<Long>();
            var items = request.items().stream().map(line -> {
                var product = Arrays.stream(products).filter(p -> p.id().equals(line.productoId())).findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Producto no encontrado"));
                if (!seen.add(line.productoId()) || line.cantidad() > product.stock()) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock insuficiente o producto repetido");
                }
                return new Linea(product.id(), product.nombre(), line.cantidad(), product.precio());
            }).toList();
            return new Cesta(customer.id(), customer.nombre(), customer.email(), items);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo calcular el total de Webpay");
        }
    }

    private void checkEnabled() {
        if (!returnUrl.startsWith("https://") || !frontendUrl.startsWith("https://") || !origins.contains(frontendUrl)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private static String redirect(String origin, String ref) { return origin + "/app/carrito?webpay=" + ref; }

    private static String owner(Jwt jwt) {
        var oid = jwt.getClaimAsString("oid");
        return jwt.getIssuer() + ":" + (oid == null ? jwt.getSubject() : oid);
    }

    private static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    private String json(Object data) {
        try { return mapper.writeValueAsString(data); }
        catch (JsonProcessingException error) { throw new IllegalStateException(error); }
    }

    private <T> T read(String data, Class<T> type) {
        try { return mapper.readValue(data, type); }
        catch (JsonProcessingException error) { throw new IllegalStateException(error); }
    }

    record Producto(Long id, String nombre, BigDecimal precio, int stock) { }
    record Cliente(Long id, String nombre, String email) { }
    record Linea(Long productoId, String producto, int cantidad, BigDecimal precioUnitario) { }
    record Cesta(Long clienteId, String cliente, String email, List<Linea> lineas) { }
    record Inicio(UUID id, String url, String token) { }
    record LineaRecibo(Long productoId, String producto, int cantidad, BigDecimal precioUnitario, UUID eventoId) { }
    record Recibo(Instant fecha, String cliente, List<LineaRecibo> lineas, int total) { }
    record Estado(String estado, String orden, int monto, Recibo comprobante) { }
}
