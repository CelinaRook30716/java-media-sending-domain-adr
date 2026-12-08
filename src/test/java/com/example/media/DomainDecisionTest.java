package com.example.media;

public final class DomainDecisionTest {
    public static void main(String[] args) {
        if (DomainDeliveryService.canDeliver("pending")) throw new AssertionError("pending domain delivered");
        if (!DomainDeliveryService.canDeliver("verified")) throw new AssertionError("verified domain blocked");
        System.out.println("PASS: unverified domains do not deliver creator results");
    }
}
