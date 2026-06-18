package com.urlshortener.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class Base62EncoderTest {

    private final Base62Encoder encoder = new Base62Encoder();

    @Test
    void testEncodeDecode() {
        long id = 100001L;
        String encoded = encoder.encode(id);
        long decoded = encoder.decode(encoded);
        
        assertEquals(id, decoded);
    }
}
