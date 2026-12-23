package com.msp.http.ssrfguard;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SsrfUrlTargetValidatorTest {

    @Test
    void allowsPublicHttpsEndpoint() throws Exception {
        InetAddress pub = InetAddress.getByAddress("api.example.com", new byte[]{93, (byte) 184, (byte) 216, 34});
        var validator = new SsrfUrlTargetValidator(h -> List.of(pub));
        assertTrue(validator.validate("https://api.example.com/webhook").safe());
    }

    @Test
    void blocksAwsMetadataLoopbackAndPrivateIps() throws Exception {
        InetAddress metadata = InetAddress.getByAddress("meta", new byte[]{(byte) 169, (byte) 254, (byte) 169, (byte) 254});
        InetAddress priv = InetAddress.getByAddress("priv", new byte[]{10, 0, 0, 5});
        assertFalse(new SsrfUrlTargetValidator(h -> List.of(metadata)).validate("http://169.254.169.254/latest").safe());
        assertFalse(new SsrfUrlTargetValidator(h -> List.of(priv)).validate("http://internal.corp/admin").safe());
        assertFalse(new SsrfUrlTargetValidator(h -> List.of()).validate("http://localhost:8080/").safe());
    }

    @Test
    void blocksNonHttpSchemesAndUserinfo() throws Exception {
        InetAddress pub = InetAddress.getByAddress("a", new byte[]{93, (byte) 184, (byte) 216, 34});
        var validator = new SsrfUrlTargetValidator(h -> List.of(pub));
        assertFalse(validator.validate("file:///etc/passwd").safe());
        assertFalse(validator.validate("https://user:pass@api.example.com/").safe());
    }
}
