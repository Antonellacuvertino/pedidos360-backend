package cl.pedidos360.pedidos;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/pedidos/webpay")
class WebpayController {
    private final WebpayCheckoutService checkout;

    WebpayController(WebpayCheckoutService checkout) { this.checkout = checkout; }

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_pedidos.write')")
    public ResponseEntity<WebpayCheckoutService.Inicio> start(@Valid @RequestBody Solicitud request,
            @AuthenticationPrincipal Jwt jwt, @RequestHeader(name = "Origin", required = false) String origin) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(checkout.start(request, jwt, origin));
    }

    @GetMapping("/estado")
    @PreAuthorize("hasAuthority('SCOPE_pedidos.read')")
    public ResponseEntity<WebpayCheckoutService.Estado> status(@RequestParam UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(checkout.status(id, jwt));
    }

    @RequestMapping(value = "/retorno", method = {RequestMethod.GET, RequestMethod.POST})
    public ResponseEntity<Void> complete(@RequestParam(name = "token_ws", required = false) String token,
            @RequestParam(name = "TBK_TOKEN", required = false) String cancellation) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer")
                .location(URI.create(checkout.returnFromWebpay(token, cancellation))).build();
    }

    record Solicitud(@NotNull @Positive Long clienteId, @NotEmpty @Size(max = 50)
            List<@NotNull @Valid Seleccion> items) { }
    record Seleccion(@NotNull @Positive Long productoId, @Positive int cantidad) { }
}
