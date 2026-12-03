package com.casaforno.casa_forno.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Conexión con Culqi (API v2, ambiente de pruebas).
 * - La llave pública (pk_test_) se usa en el navegador: el Checkout entrega un token de un solo uso.
 *   El número de tarjeta nunca pasa por este servidor.
 * - La llave secreta (sk_test_) solo vive aquí y crea el cargo (POST /v2/charges, monto en céntimos).
 */
@Service
public class PasarelaPagoService {

    private static final Logger log = LoggerFactory.getLogger(PasarelaPagoService.class);
    private static final ParameterizedTypeReference<Map<String, Object>> MAPA = new ParameterizedTypeReference<>() { };
    private static final Pattern TOKEN_VALIDO = Pattern.compile("[A-Za-z0-9_]{5,64}");

    /** estado: approved o rejected; detalle: motivo de rechazo informado por Culqi. */
    public record ResultadoPago(String id, String estado, String detalle) {
        public boolean aprobado() {
            return "approved".equals(estado);
        }
    }

    private final RestClient http;
    private final String publicKey;
    private final String secretKey;

    public PasarelaPagoService(@Value("${culqi.api-url:https://api.culqi.com/v2}") String apiUrl,
                               @Value("${culqi.public-key:}") String publicKey,
                               @Value("${culqi.secret-key:}") String secretKey) {
        this.publicKey = publicKey == null ? "" : publicKey.trim();
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.http = RestClient.builder().baseUrl(apiUrl).build();
    }

    public boolean estaConfigurada() {
        return !publicKey.isEmpty() && !secretKey.isEmpty();
    }

    public String getPublicKey() {
        return publicKey;
    }

    /** Culqi trabaja con enteros en céntimos: S/ 12.50 se envía como 1250. */
    public static long aCentimos(BigDecimal monto) {
        return monto.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /** Crea el cargo. El monto lo decide el servidor, nunca el navegador. */
    public ResultadoPago cobrar(BigDecimal monto, String token, String correo, String descripcion) {
        if (token == null || !TOKEN_VALIDO.matcher(token).matches()) {
            throw new IllegalArgumentException("Los datos de pago no son válidos. Intenta de nuevo.");
        }
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("amount", aCentimos(monto));
        cuerpo.put("currency_code", "PEN");
        cuerpo.put("email", correo);
        cuerpo.put("source_id", token);
        cuerpo.put("description", recortar(descripcion, 80));

        try {
            Map<String, Object> respuesta = http.post()
                    .uri("/charges")
                    .header("Authorization", "Bearer " + secretKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(MAPA);
            if (respuesta == null) {
                throw new IllegalStateException("La pasarela no respondió.");
            }
            String id = texto(respuesta.get("id"));
            String tipo = respuesta.get("outcome") instanceof Map<?, ?> o ? texto(o.get("type")) : "";
            boolean exitoso = !id.isEmpty() && (tipo.isEmpty() || "venta_exitosa".equals(tipo));
            log.info("Culqi respondió al cargo: cargoId={} resultado={}", id, tipo);
            return new ResultadoPago(id, exitoso ? "approved" : "rejected", tipo);
        } catch (RestClientResponseException ex) {
            String error = ex.getResponseBodyAsString();
            log.warn("Culqi rechazó el cargo ({}): {}", ex.getStatusCode(), error);
            if (ex.getStatusCode().is4xxClientError()) {
                String motivo = campo(error, "decline_code");
                if (motivo.isEmpty()) {
                    motivo = campo(error, "code");
                }
                return new ResultadoPago(campo(error, "charge_id"), "rejected", motivo);
            }
            throw new IllegalStateException("La pasarela de pagos no está disponible. Intenta en unos minutos.");
        }
    }

    /** Devuelve el dinero de un cargo aprobado (si luego falla el registro del pedido). */
    public void reembolsar(String idCargo, BigDecimal monto) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("amount", aCentimos(monto));
        cuerpo.put("charge_id", idCargo);
        cuerpo.put("reason", "solicitud_comprador");
        try {
            http.post()
                    .uri("/refunds")
                    .header("Authorization", "Bearer " + secretKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            log.error("No se pudo reembolsar automáticamente el cargo {}. Hazlo desde el CulqiPanel.", idCargo, ex);
        }
    }

    public static String mensajeDeRechazo(ResultadoPago pago) {
        String detalle = pago.detalle() == null ? "" : pago.detalle();
        return switch (detalle) {
            case "insufficient_funds" -> "Pago rechazado: fondos insuficientes.";
            case "incorrect_cvv" -> "Pago rechazado: el código de seguridad (CVV) es incorrecto.";
            case "stolen_card", "lost_card", "fraudulent" -> "Pago rechazado por seguridad.";
            case "contact_issuer", "issuer_decline_operation" ->
                    "Pago rechazado: comunícate con el banco emisor de la tarjeta.";
            case "issuer_not_available", "processing_error" ->
                    "El banco no pudo procesar el pago ahora. Intenta de nuevo.";
            case "invalid_card" -> "Pago rechazado: tarjeta no válida.";
            default -> "El pago fue rechazado. Prueba con otro medio de pago.";
        };
    }

    private static String campo(String json, String nombre) {
        if (json == null) {
            return "";
        }
        Matcher m = Pattern.compile("\"" + Pattern.quote(nombre) + "\"\\s*:\\s*\"([^\"\\\\]*)\"").matcher(json);
        return m.find() ? m.group(1) : "";
    }

    private static String recortar(String texto, int max) {
        String t = texto == null ? "" : texto;
        return t.length() <= max ? t : t.substring(0, max);
    }

    private static String texto(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
