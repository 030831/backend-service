package com.hyunjun.backend.order.integration;

import com.hyunjun.backend.support.TestBrowser;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

class OrderPagingIntegrationTest extends OrderIntegrationTestSupport {

    @Test
    void 내_주문을_주문_수_기준으로_나누고_각_주문의_항목은_모두_준다() {
        // given
        TestBrowser seller = openStore("seller@example.com", "철수상점");
        Long tshirtId = registerSku(seller, "tshirt", 10000L, 50);
        Long sockId = registerSku(seller, "sock", 3000L, 50);
        Long hatId = registerSku(seller, "hat", 7000L, 50);

        TestBrowser buyer = loggedInCustomer("buyer@example.com", "영희");
        TestBrowser other = loggedInCustomer("other@example.com", "민수");

        long oldest = placeOrder(buyer, 10000L, line(tshirtId, 1));
        long middle = placeOrder(buyer, 13000L, line(tshirtId, 1), line(sockId, 1));
        placeOrder(other, 3000L, line(sockId, 1));
        long newest = placeOrder(buyer, 20000L, line(tshirtId, 1), line(sockId, 1), line(hatId, 1));

        // when
        HttpResponse<String> firstResponse = buyer.get("/orders/me?page=0&size=2");
        HttpResponse<String> secondResponse = buyer.get("/orders/me?page=1&size=2");
        HttpResponse<String> thirdResponse = buyer.get("/orders/me?page=2&size=2");

        // then
        assertThat(firstResponse.statusCode()).isEqualTo(200);
        assertThat(body(firstResponse).get("content")).hasSize(2);
        assertThat(body(firstResponse).get("content").get(0).get("id").asLong()).isEqualTo(newest);
        assertThat(body(firstResponse).get("content").get(0).get("lines")).hasSize(3);

        assertThat(body(firstResponse).get("content").get(1).get("id").asLong()).isEqualTo(middle);
        assertThat(body(firstResponse).get("content").get(1).get("lines")).hasSize(2);
        assertThat(body(firstResponse).get("totalElements").asLong()).isEqualTo(3);
        assertThat(body(firstResponse).get("totalPages").asLong()).isEqualTo(2);

        assertThat(body(secondResponse).get("content")).hasSize(1);
        assertThat(body(secondResponse).get("content").get(0).get("id").asLong()).isEqualTo(oldest);
        assertThat(body(secondResponse).get("content").get(0).get("lines")).hasSize(1);

        assertThat(body(thirdResponse).get("content")).isEmpty();
        assertThat(body(thirdResponse).get("page").asLong()).isEqualTo(2);
        assertThat(body(thirdResponse).get("totalElements").asLong()).isEqualTo(3);
    }

    @Test
    void 주문이_없고_인자를_생략하면_기본값으로_빈_페이지를_준다() {
        // given
        TestBrowser buyer = loggedInCustomer("buyer@example.com", "영희");

        // when
        HttpResponse<String> response = buyer.get("/orders/me");

        // then
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body(response).get("content")).isEmpty();
        assertThat(body(response).get("page").asLong()).isZero();
        assertThat(body(response).get("size").asLong()).isEqualTo(20);
        assertThat(body(response).get("totalElements").asLong()).isZero();
        assertThat(body(response).get("totalPages").asLong()).isZero();
    }

    @Test
    void 범위_밖의_페이지_입력은_400이고_size_1과_100은_200이다() {
        // given
        TestBrowser buyer = loggedInCustomer("buyer@example.com", "영희");

        // when & then
        assertThat(buyer.get("/orders/me?page=-1").statusCode()).isEqualTo(400);
        assertThat(buyer.get("/orders/me?size=0").statusCode()).isEqualTo(400);
        assertThat(buyer.get("/orders/me?size=101").statusCode()).isEqualTo(400);
        assertThat(buyer.get("/orders/me?page=abc").statusCode()).isEqualTo(400);
        assertThat(buyer.get("/orders/me?size=1").statusCode()).isEqualTo(200);
        assertThat(buyer.get("/orders/me?size=100").statusCode()).isEqualTo(200);
    }
}
