package cl.pedidos360.pedidos;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

final class PedidoIdentity {
    private PedidoIdentity() { }

    static String owner(Jwt jwt) {
        String id = jwt.getClaimAsString("oid");
        if (id == null || id.isBlank()) id = jwt.getSubject();
        if (jwt.getIssuer() == null || id == null || id.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return jwt.getIssuer() + ":" + id;
    }
}
