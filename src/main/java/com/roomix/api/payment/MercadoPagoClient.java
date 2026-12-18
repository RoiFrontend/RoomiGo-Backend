package com.roomix.api.payment;

import com.roomix.api.exception.PaymentGatewayException;
import com.roomix.api.exception.PaymentUnavailableException;
import com.roomix.api.payment.MercadoPagoModels.PaymentInfo;
import com.roomix.api.payment.MercadoPagoModels.PreferenceRequest;
import com.roomix.api.payment.MercadoPagoModels.PreferenceResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.PreferenceClient;
import com.mercadopago.client.preference.PreferenceBackUrlsRequest;
import com.mercadopago.client.preference.PreferenceItemRequest;
import com.mercadopago.core.MPRequestOptions;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.exceptions.MPException;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Verifica al vendedor, crea preferencias y consulta pagos de Mercado Pago.
 * El access token nunca sale del backend ni se registra en el log.
 */
@Component
@Slf4j
public class MercadoPagoClient {

    private final MercadoPagoProperties properties;
    private final RestClient restClient;

    public MercadoPagoClient(MercadoPagoProperties properties) {
        this.properties = properties;
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .baseUrl(properties.apiBaseUrl())
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * Crea una preferencia de Checkout Pro.
     *
     * @param idempotencyKey clave única por intento para que un reintento de red no duplique la preferencia
     */
    public PreferenceResponse createPreference(PreferenceRequest request, String idempotencyKey) {
        ensureConfigured();
        var urls = request.backUrls();
        var payload = com.mercadopago.client.preference.PreferenceRequest.builder()
                .externalReference(request.externalReference())
                .backUrls(PreferenceBackUrlsRequest.builder().success(urls.success())
                        .failure(urls.failure()).pending(urls.pending()).build())
                .autoReturn(request.autoReturn()).notificationUrl(request.notificationUrl())
                .statementDescriptor(request.statementDescriptor()).metadata(request.metadata())
                .items(request.items().stream().map(i -> PreferenceItemRequest.builder()
                        .id(i.id()).title(i.title()).description(i.description()).quantity(i.quantity())
                        .currencyId(i.currencyId()).unitPrice(i.unitPrice()).build()).toList())
                .build();
        try {
            var options = MPRequestOptions.builder().accessToken(properties.accessToken())
                    .customHeaders(java.util.Map.of("X-Idempotency-Key", idempotencyKey)).build();
            var pref = new PreferenceClient().create(payload, options);
            return new PreferenceResponse(pref.getId(), pref.getInitPoint(), pref.getSandboxInitPoint());
        } catch (MPApiException | MPException ex) {
            throw new PaymentGatewayException("No se pudo iniciar el pago con Mercado Pago.", ex);
        }
    }

    public PaymentInfo getPayment(String paymentId) {
        ensureConfigured();
        try {
            var options = MPRequestOptions.builder().accessToken(properties.accessToken()).build();
            var p = new PaymentClient().get(Long.valueOf(paymentId), options);
            return new PaymentInfo(p.getId(), p.getStatus(), p.getStatusDetail(), p.getExternalReference(),
                    p.getTransactionAmount(), p.getCurrencyId(), p.getPaymentMethodId(), p.getPaymentTypeId(),
                    p.getDateApproved(), p.isLiveMode());
        } catch (MPApiException ex) {
            if (ex.getStatusCode() == 404) {
                throw new PaymentNotFound();
            }
            throw new PaymentGatewayException("No se pudo consultar el pago en Mercado Pago.", ex);
        } catch (MPException ex) {
            throw new PaymentGatewayException("No se pudo conectar con Mercado Pago.", ex);
        }
    }

    public static final class PaymentNotFound extends com.roomix.api.exception.ResourceNotFoundException {
        public PaymentNotFound() {
            super("El pago no existe en Mercado Pago.");
        }
    }

    record Seller(java.util.List<String> tags) {
        boolean isReal() {
            return tags != null && !tags.contains("test_user");
        }
    }

    // La instancia y su token son inmutables. Solo se cachea una verificación positiva.
    private volatile boolean verifiedSeller;

    private void ensureConfigured() {
        if (!properties.isConfigured()) {
            throw new PaymentUnavailableException("La pasarela de pagos no está configurada en este entorno.");
        }
        if (!properties.requireLive() || verifiedSeller) return;
        try {
            Seller seller = restClient.get().uri("/users/me")
                    .headers(headers -> headers.setBearerAuth(properties.accessToken()))
                    .retrieve().body(Seller.class);
            if (seller == null || !seller.isReal()) {
                throw new PaymentUnavailableException("La cuenta vendedora no está habilitada para cobros reales.");
            }
            verifiedSeller = true;
        } catch (RestClientException ex) {
            throw new PaymentGatewayException("No se pudo verificar la cuenta vendedora.", ex);
        }
    }
}
