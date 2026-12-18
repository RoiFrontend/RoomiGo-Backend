package com.roomix.api;

import com.roomix.api.exception.PaymentUnavailableException;
import com.roomix.api.payment.*;
import com.roomix.api.payment.MercadoPagoModels.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductionPaymentTest {
    private final MercadoPagoProperties prod = new MercadoPagoProperties("TEST-example", "", "", "",
            "https://api.mercadopago.com", "ROOMIGO", true);

    @Test
    void refusesTestTokenAndSandboxFallback() {
        assertThat(prod.isConfigured()).isFalse();
        String sandbox = "https://sandbox.mercadopago.com.pe/checkout";
        assertThatThrownBy(() -> prod.checkoutUrl(new PreferenceResponse("id", null, sandbox)))
                .isInstanceOf(PaymentUnavailableException.class);
        String live = "https://www.mercadopago.com.pe/checkout";
        assertThat(prod.checkoutUrl(new PreferenceResponse("id", live, sandbox))).isEqualTo(live);
    }

    @Test
    void ignoresTestAndUnidentifiedPaymentsBeforeDatabaseAccess() {
        var reconciler = new PaymentReconciler(null, prod, null, null);
        var info = mock(PaymentInfo.class);
        when(info.externalReference()).thenReturn("BOOKING-1");
        when(info.liveMode()).thenReturn(false, (Boolean) null);
        assertThat(reconciler.apply(info)).isEmpty();
        assertThat(reconciler.apply(info)).isEmpty();
    }
}
