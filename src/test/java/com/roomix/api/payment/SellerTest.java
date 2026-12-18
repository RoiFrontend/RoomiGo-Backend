package com.roomix.api.payment;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class SellerTest {
    @Test
    void rejectsTestOrUnidentifiedSellers() {
        assertThat(new MercadoPagoClient.Seller(List.of("normal", "test_user")).isReal()).isFalse();
        assertThat(new MercadoPagoClient.Seller(null).isReal()).isFalse();
        assertThat(new MercadoPagoClient.Seller(List.of("normal")).isReal()).isTrue();
    }
}
