package com.hyunjun.backend.payment.toss;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class TossConfigTest {

    @Autowired
    TossProperties properties;

    @Autowired
    TossClient tossClient;

    @Test
    void 설정_파일의_토스_값을_읽는다() {
        // when & then
        assertThat(properties.baseUrl()).isEqualTo("https://api.tosspayments.com");
        assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(3));
        assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void 토스_클라이언트가_빈으로_등록된다() {
        // when & then
        assertThat(tossClient).isInstanceOf(RestTossClient.class);
    }
}
