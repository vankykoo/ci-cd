package com.example.shorturl.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Base62Encoder工具类测试
 */
class Base62EncoderTest {
    
    @Test
    void testEncode_BasicCases() {
        assertEquals("000000", Base62Encoder.encode(0));
        assertEquals("000001", Base62Encoder.encode(1));
        assertEquals("00000a", Base62Encoder.encode(10));
        assertEquals("00000A", Base62Encoder.encode(36));
        assertEquals("00000z", Base62Encoder.encode(35));
        assertEquals("00000Z", Base62Encoder.encode(61));
        assertEquals("000010", Base62Encoder.encode(62));
    }
    
    @Test
    void testEncode_LargeNumbers() {
        String encoded = Base62Encoder.encode(1000000);
        // 62^3 < 1000000 < 62^4, so length should be at least 4, plus padding to 6
        assertEquals(6, encoded.length());
        
        encoded = Base62Encoder.encode(Long.MAX_VALUE);
        assertTrue(encoded.length() >= 6);
    }
    
    @Test
    void testEncodeDecode_Reversible() {
        long[] testNumbers = {0, 1, 62, 1000, 1000000, 999999999L, Long.MAX_VALUE / 1000};
        
        for (long num : testNumbers) {
            String encoded = Base62Encoder.encode(num);
            long decoded = Base62Encoder.decode(encoded);
            assertEquals(num, decoded, "编码解码应该可逆: " + num);
        }
    }
}