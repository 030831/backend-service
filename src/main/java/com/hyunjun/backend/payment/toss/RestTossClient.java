package com.hyunjun.backend.payment.toss;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
public class RestTossClient implements TossClient {

    private static final Set<String> TRANSIENT_ERROR_CODES = Set.of(
            "PROVIDER_ERROR", "CARD_PROCESSING_ERROR",
            "ALREADY_PROCESSING_REQUEST", "IDEMPOTENT_REQUEST_PROCESSING",
            "FORBIDDEN_CONSECUTIVE_REQUEST"
    );

    private final RestClient tossRestClient;

    @Override
    public TossResult confirm(String paymentKey, String orderId, long amount, String idempotencyKey) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("paymentKey", paymentKey);
        body.put("orderId", orderId);
        body.put("amount", amount);

        return call(() -> tossRestClient.post()
                .uri("/v1/payments/confirm")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(TossPayment.class));
    }

    @Override
    public TossResult getPayment(String paymentKey) {
        return call(() -> tossRestClient.get()
                .uri("/v1/payments/{paymentKey}", paymentKey)
                .retrieve()
                .body(TossPayment.class));
    }

    @Override
    public TossResult cancel(String paymentKey, String cancelReason,
                             Long cancelAmount, String idempotencyKey) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("cancelReason", cancelReason);

        if (cancelAmount != null) {
            body.put("cancelAmount", cancelAmount);
        }

        return call(() -> tossRestClient.post()
                .uri("/v1/payments/{paymentKey}/cancel", paymentKey)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(TossPayment.class));
    }

    private TossError readError(RestClientResponseException exception) {
        try {
            return exception.getResponseBodyAs(TossError.class);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private TossResult fromErrorResponse(RestClientResponseException exception) {
        int status = exception.getStatusCode().value();
        TossError error = readError(exception);

        if (error == null || error.code() == null) {
            return new TossResult.Unknown("오류 응답의 본문을 읽지 못했습니다: HTTP " + status);
        }

        if (exception.getStatusCode().is5xxServerError()) {
            return new TossResult.Unknown("HTTP " + status + " " + error.code());
        }

        if (TRANSIENT_ERROR_CODES.contains(error.code())) {
            return new TossResult.Unknown("HTTP " + status + " " + error.code());
        }

        return new TossResult.Rejected(error.code(), error.message());
    }

    private TossResult call(Supplier<TossPayment> request) {
        try {
            TossPayment payment = request.get();

            if (payment == null || payment.paymentKey() == null || payment.status() == null) {
                return new TossResult.Unknown("성공 응답의 본문을 읽지 못했습니다.");
            } else {
                return new TossResult.Success(payment);
            }
        } catch (RestClientResponseException exception) {
            return fromErrorResponse(exception);
        } catch (RestClientException exception) {
            return new TossResult.Unknown("응답을 받지 못했거나 읽지 못했습니다: " + exception.getClass().getSimpleName());
        }
    }
}
