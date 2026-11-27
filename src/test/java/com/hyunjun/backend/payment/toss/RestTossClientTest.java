package com.hyunjun.backend.payment.toss;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import mockwebserver3.SocketEffect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class RestTossClientTest {

    static final String SECRET_KEY = "test_sk_abc123";
    static final Duration READ_TIMEOUT = Duration.ofMillis(300);

    static final String DONE_PAYMENT = """
            {
                "version": "2022-11-16",
                "paymentKey": "pay-key-1",
                "orderId": "toss-order-1",
                "status": "DONE",
                "method": "카드",
                "totalAmount": 30000,
                "balanceAmount": 30000,
                "requestedAt": "2026-11-24T12:20:00+09:00",
                "approvedAt": "2026-11-24T12:20:30+09:00",
                "isPartialCancelable": true,
                "cancels": null,
                "card": {"issuerCode": "71", "installmentPlanMonths": 0}
            }
            """;

    static final String PARTIAL_CANCELED_PAYMENT = """
            {
                "paymentKey": "pay-key-1",
                "orderId": "toss-order-1",
                "status": "PARTIAL_CANCELED",
                "totalAmount": 30000,
                "balanceAmount": 20000,
                "approvedAt": "2026-11-24T12:20:30+09:00",
                "isPartialCancelable": true,
                "cancels": [
                    {
                        "transactionKey": "tx-cancel-1",
                        "cancelReason": "단순 변심",
                        "cancelAmount": 10000,
                        "refundableAmount": 20000,
                        "canceledAt": "2026-11-24T13:00:00+09:00",
                        "cancelStatus": "DONE"
                    }
                ]
            }
            """;

    final JsonMapper jsonMapper = JsonMapper.builder().build();

    MockWebServer server;
    TossClient client;

    @BeforeEach
    void 가짜_토스_서버를_켠다() throws Exception {
        server = new MockWebServer();
        server.start();

        TossProperties properties = new TossProperties(
                server.url("/").toString(), SECRET_KEY,
                Duration.ofSeconds(1), READ_TIMEOUT
        );

        RestClient restClient = new TossClientConfig().tossRestClient(RestClient.builder(), properties);
        client = new RestTossClient(restClient);
    }

    @AfterEach
    void 가짜_토스_서버를_끈다() {
        server.close();
    }

    @Test
    void 승인_요청은_인증_헤더와_멱등키_헤더와_본문_세_값을_보낸다() throws Exception {
        // given
        server.enqueue(json(200, DONE_PAYMENT));

        // when
        client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        RecordedRequest request = server.takeRequest();
        String expectedAuth = "Basic " + Base64.getEncoder()
                .encodeToString((SECRET_KEY + ":").getBytes(StandardCharsets.UTF_8));
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getUrl().encodedPath()).isEqualTo("/v1/payments/confirm");
        assertThat(request.getHeaders().get("Authorization")).isEqualTo(expectedAuth);
        assertThat(request.getHeaders().get("Content-Type")).startsWith("application/json");
        assertThat(request.getHeaders().get("Idempotency-Key")).isEqualTo("confirm-key-1");

        JsonNode body = jsonMapper.readTree(request.getBody().utf8());
        assertThat(body.get("paymentKey").asString()).isEqualTo("pay-key-1");
        assertThat(body.get("orderId").asString()).isEqualTo("toss-order-1");
        assertThat(body.get("amount").asLong()).isEqualTo(30_000);
        assertThat(body.size()).isEqualTo(3);
    }

    @Test
    void 승인_전_결제를_조회하면_결제수단이_비어있다() {
        // given
        server.enqueue(json(200, """
                {
                    "paymentKey": "pay-key-1",
                    "orderId": "toss-order-1",
                    "status": "IN_PROGRESS",
                    "method": null,
                    "totalAmount": 30000,
                    "balanceAmount": 30000,
                    "approvedAt": null,
                    "isPartialCancelable": true,
                    "cancels": null
                }
                """));

        // when
        TossResult result = client.getPayment("pay-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Success.class);

        TossPayment payment = ((TossResult.Success) result).payment();
        assertThat(payment.status()).isEqualTo("IN_PROGRESS");
        assertThat(payment.method()).isNull();
        assertThat(payment.approvedAt()).isNull();
    }

    @Test
    void 조회_요청은_GET으로_paymentKey_주소를_부른다() throws Exception {
        // given
        server.enqueue(json(200, DONE_PAYMENT));

        // when
        TossResult result = client.getPayment("pay-key-1");

        // then
        RecordedRequest request = server.takeRequest();
        assertThat(request.getMethod()).isEqualTo("GET");
        assertThat(request.getUrl().encodedPath()).isEqualTo("/v1/payments/pay-key-1");
        assertThat(request.getHeaders().get("Authorization")).startsWith("Basic ");
        assertThat(result).isInstanceOf(TossResult.Success.class);
    }

    @Test
    void 취소_요청은_멱등키_헤더와_사유와_금액을_보낸다() throws Exception {
        // given
        server.enqueue(json(200, PARTIAL_CANCELED_PAYMENT));

        // when
        TossResult result = client.cancel("pay-key-1", "단순 변심",
                10_000L, "cancel-key-1");

        // then
        RecordedRequest request = server.takeRequest();
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getUrl().encodedPath()).isEqualTo("/v1/payments/pay-key-1/cancel");
        assertThat(request.getHeaders().get("Idempotency-Key")).isEqualTo("cancel-key-1");

        JsonNode body = jsonMapper.readTree(request.getBody().utf8());
        assertThat(body.get("cancelReason").asString()).isEqualTo("단순 변심");
        assertThat(body.get("cancelAmount").asLong()).isEqualTo(10_000);

        TossPayment payment = ((TossResult.Success) result).payment();
        assertThat(payment.status()).isEqualTo("PARTIAL_CANCELED");
        assertThat(payment.balanceAmount()).isEqualTo(20_000);
        assertThat(payment.cancels()).hasSize(1);
        assertThat(payment.cancels().get(0).transactionKey()).isEqualTo("tx-cancel-1");
        assertThat(payment.cancels().get(0).cancelAmount()).isEqualTo(10_000);
        assertThat(payment.cancels().get(0).cancelStatus()).isEqualTo("DONE");
    }

    @Test
    void 전액_취소는_cancelAmount를_보내지_않는다() throws Exception {
        // given
        server.enqueue(json(200, PARTIAL_CANCELED_PAYMENT));

        // when
        client.cancel("pay-key-1", "결제 확인 실패로 자동 취소", null, "cancel-key-2");

        // then
        JsonNode body = jsonMapper.readTree(server.takeRequest().getBody().utf8());
        assertThat(body.has("cancelAmount")).isFalse();
        assertThat(body.get("cancelReason").asString()).isEqualTo("결제 확인 실패로 자동 취소");
    }

    @Test
    void 승인_성공_응답을_읽는다() {
        // given
        server.enqueue(json(200, DONE_PAYMENT));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Success.class);

        TossPayment payment = ((TossResult.Success) result).payment();
        assertThat(payment.paymentKey()).isEqualTo("pay-key-1");
        assertThat(payment.orderId()).isEqualTo("toss-order-1");
        assertThat(payment.status()).isEqualTo("DONE");
        assertThat(payment.method()).isEqualTo("카드");
        assertThat(payment.totalAmount()).isEqualTo(30_000);
        assertThat(payment.balanceAmount()).isEqualTo(30_000);
        assertThat(payment.partialCancelable()).isTrue();
        assertThat(payment.approvedAt()).isEqualTo(Instant.parse("2026-11-24T03:20:30Z"));
        assertThat(payment.cancels()).isNull();
    }

    @Test
    void 오류_코드가_오면_거절이다() {
        // given
        server.enqueue(json(403, """
                {"code": "REJECT_CARD_PAYMENT", "message": "한도초과 혹은 잔액부족으로 결제에 실패했습니다."}
                """));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isEqualTo(new TossResult.Rejected(
                "REJECT_CARD_PAYMENT", "한도초과 혹은 잔액부족으로 결제에 실패했습니다."
        ));
    }

    @Test
    void 없는_결제를_조회하면_코드와_함께_거절이다() {
        // given
        server.enqueue(json(404, """
                {"code": "NOT_FOUND_PAYMENT", "message": "존재하지 않는 결제 정보 입니다."}
                """));

        // when
        TossResult result = client.getPayment("no-such-key");

        // then
        assertThat(result).isInstanceOf(TossResult.Rejected.class);
        assertThat(((TossResult.Rejected) result).code()).isEqualTo("NOT_FOUND_PAYMENT");
    }

    @Test
    void 이미_취소된_결제는_코드와_함께_거절이다() {
        // given
        server.enqueue(json(400, """
                {"code": "ALREADY_CANCELED_PAYMENT", "message": "이미 취소된 결제 입니다."}
                """));

        // when
        TossResult result = client.cancel("pay-key-1", "단순 변심", null, "cancel-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Rejected.class);
        assertThat(((TossResult.Rejected) result).code()).isEqualTo("ALREADY_CANCELED_PAYMENT");
    }

    @Test
    void 같은_멱등키_요청이_처리_중이라는_409는_결과_모름이다() {
        // given
        server.enqueue(json(409, """
                {"code": "IDEMPOTENT_REQUEST_PROCESSING", "message": "이전 멱등 요청이 처리중입니다."}
                """));

        // when
        TossResult result = client.cancel("pay-key-1", "단순 변심", 10_000L, "cancel-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
    }

    @Test
    void 반복_요청이라는_403은_결과_모름이다() {
        // given
        server.enqueue(json(403, """
                {"code": "FORBIDDEN_CONSECUTIVE_REQUEST", "message": "반복적인 요청은 허용되지 않습니다."}
                """));

        // when
        TossResult result = client.cancel("pay-key-1", "단순 변심",
                10_000L, "cancel-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(((TossResult.Unknown) result).reason()).contains("FORBIDDEN_CONSECUTIVE_REQUEST");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PROVIDER_ERROR", "CARD_PROCESSING_ERROR", "ALREADY_PROCESSING_REQUEST"})
    void 일시_오류_코드는_400이어도_결과_모름이다(String code) {
        // given
        server.enqueue(json(400, """
                {"code": "%s", "message": "일시적인 오류가 발생했습니다."}
                """.formatted(code)));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(((TossResult.Unknown) result).reason()).contains(code);
    }

    @Test
    void 토스_서버_오류_500은_결과_모름이다() {
        // given
        server.enqueue(json(500, """
                {"code": "FAILED_PAYMENT_INTERNAL_SYSTEM_PROCESSING", "message": "결제가 완료되지 않았어요. 다시 시도해주세요."}
                """));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(((TossResult.Unknown) result).reason()).contains("FAILED_PAYMENT_INTERNAL_SYSTEM_PROCESSING");
    }

    @Test
    void 응답이_대기_시간_안에_오지_않으면_결과_모름이다() {
        // given
        server.enqueue(new MockResponse.Builder()
                .code(200)
                .addHeader("Content-Type", "application/json")
                .body(DONE_PAYMENT)
                .headersDelay(3, TimeUnit.SECONDS)
                .build());

        // when
        long startedAt = System.nanoTime();
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");
        Duration waited = Duration.ofNanos(System.nanoTime() - startedAt);

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(waited).isBetween(READ_TIMEOUT, Duration.ofSeconds(2));
    }

    @Test
    void 헤더는_왔는데_본문이_멈추면_결과_모름이다() {
        // given
        server.enqueue(new MockResponse.Builder()
                .code(200)
                .addHeader("Content-Type", "application/json")
                .body(DONE_PAYMENT)
                .bodyDelay(3, TimeUnit.SECONDS)
                .build());

        // when
        long startedAt = System.nanoTime();
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");
        Duration waited = Duration.ofNanos(System.nanoTime() - startedAt);

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(waited).isLessThan(Duration.ofSeconds(2));
    }

    @Test
    void 응답_도중에_연결이_끊기면_결과_모름이다() {
        // given
        server.enqueue(new MockResponse.Builder()
                .onResponseStart(new SocketEffect.CloseSocket())
                .build());

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(server.getRequestCount()).isEqualTo(1);
    }

    @Test
    void 서버에_연결하지_못하면_결과_모름이다() {
        // given
        server.close();

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
    }

    @Test
    void 성공인데_본문이_깨졌으면_결과_모름이다() {
        // given
        server.enqueue(json(200, "{\"paymentKey\": \"pay-key-1\", \"status\":"));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
    }

    @Test
    void 성공인데_본문이_비었으면_결과_모름이다() {
        // given
        server.enqueue(json(200, "{}"));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
    }

    @Test
    void 성공인데_본문이_아예_없으면_결과_모름이다() {
        // given
        server.enqueue(json(200, ""));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(((TossResult.Unknown) result).reason()).isEqualTo("성공 응답의 본문을 읽지 못했습니다.");
    }

    @Test
    void 성공인데_status가_없으면_결과_모름이다() {
        // given
        server.enqueue(json(200, """
                {
                    "paymentKey": "pay-key-1",
                    "totalAmount": 30000,
                    "balanceAmount": 30000,
                    "isPartialCancelable": true
                }
                """));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(((TossResult.Unknown) result).reason()).isEqualTo("성공 응답의 본문을 읽지 못했습니다.");
    }

    @Test
    void 성공인데_paymentKey가_없으면_결과_모름이다() {
        // given
        server.enqueue(json(200, """
                {
                    "status": "DONE",
                    "totalAmount": 30000,
                    "balanceAmount": 30000,
                    "isPartialCancelable": true
                }
                """));

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
        assertThat(((TossResult.Unknown) result).reason()).isEqualTo("성공 응답의 본문을 읽지 못했습니다.");
    }

    @Test
    void 오류인데_본문에_코드가_없으면_결과_모름이다() {
        // given
        server.enqueue(new MockResponse.Builder()
                .code(400)
                .addHeader("Content-Type", "text/html")
                .body("<html>Bad Request</html>")
                .build());

        // when
        TossResult result = client.confirm("pay-key-1", "toss-order-1", 30_000, "confirm-key-1");

        // then
        assertThat(result).isInstanceOf(TossResult.Unknown.class);
    }

    private MockResponse json(int status, String body) {
        return new MockResponse.Builder()
                .code(status)
                .addHeader("Content-Type", "application/json")
                .body(body)
                .build();
    }

}