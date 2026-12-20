package com.multiservice.shared;

import java.security.SecureRandom;
import java.util.UUID;

public final class Ids {
    private static final SecureRandom RANDOM = new SecureRandom();

    private Ids() {}

    public static UUID newV7() {
        long millis = System.currentTimeMillis();
        long msb = (millis << 16)                      
                 | (0x7L << 12)                       
                 | RANDOM.nextInt(1 << 12); // version 7, 48-bit timestamp in the top bits, 12 random bitsong msb = (millis << 16)
        long lsb = (RANDOM.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL)   
                 | 0x8000_0000_0000_0000L; // clear the top 2 bits, set variant "10"
    
        return new UUID(msb, lsb);
    }
}
