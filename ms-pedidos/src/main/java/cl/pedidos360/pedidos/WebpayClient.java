package cl.pedidos360.pedidos;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
class WebpayClient {
    private static final String HOST = "https://webpay3gint.transbank.cl";
    private static final String TRANSACTIONS = "/rswebpaytransaction/api/webpay/v1.2/transactions";
    // Public credentials published by Transbank for Webpay Plus integration only.
    private static final String TEST_COMMERCE = "597055555532";
    private static final String TEST_KEY = "579B532A7440BB0C9079DED94D31EA1615BACEB56610332264630D42D0A36B1C";
    private final RestClient client;

    WebpayClient(RestClient.Builder builder) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(4));
        factory.setReadTimeout(Duration.ofSeconds(8));
        client = builder.clone().baseUrl(HOST).requestFactory(factory)
                .defaultHeader("Tbk-Api-Key-Id", TEST_COMMERCE)
                .defaultHeader("Tbk-Api-Key-Secret", TEST_KEY)
                .build();
    }

    Created create(String order, String session, int amount, String returnUrl) {
        try {
            var created = client.post().uri(TRANSACTIONS).body(Map.of(
                    "buy_order", order, "session_id", session, "amount", amount, "return_url", returnUrl))
                    .retrieve().body(Created.class);
            if (created != null && validToken(created.token()) && safeFormUrl(created.url())) return created;
        } catch (RestClientException ignored) {
            // Do not expose provider headers, tokens or error payloads.
        }
        throw unavailable();
    }

    Result confirm(String token) {
        try {
            var result = client.put().uri(TRANSACTIONS + "/{token}", token).retrieve().body(Result.class);
            if (result != null) return result;
        } catch (RestClientException ignored) {
            // A lost response may mean commit succeeded. Consult status before deciding.
        }
        try {
            var result = client.get().uri(TRANSACTIONS + "/{token}", token).retrieve().body(Result.class);
            if (result != null && !"INITIALIZED".equals(result.status())) return result;
        } catch (RestClientException ignored) {
        }
        throw unavailable();
    }

    static boolean validToken(String token) {
        return token != null && token.matches("[0-9a-fA-F]{64}");
    }

    static boolean safeFormUrl(String value) {
        try {
            URI uri = URI.create(value);
            return "https".equals(uri.getScheme()) && "webpay3gint.transbank.cl".equals(uri.getHost())
                    && uri.getPort() == -1 && uri.getUserInfo() == null && uri.getRawQuery() == null
                    && uri.getFragment() == null && "/webpayserver/initTransaction".equals(uri.getPath());
        } catch (IllegalArgumentException | NullPointerException invalid) {
            return false;
        }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Webpay de integracion no respondio correctamente");
    }

    record Created(String token, String url) { }
    record Result(String status, java.math.BigDecimal amount, @JsonProperty("buy_order") String buyOrder,
            @JsonProperty("session_id") String sessionId, @JsonProperty("response_code") Integer responseCode) { }
}
