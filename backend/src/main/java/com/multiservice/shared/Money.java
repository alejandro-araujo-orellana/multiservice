package com.multiservice.shared;
import jakarta.persistence.Embeddable;

@Embeddable
public record Money(long cents) {
    public static final Money ZERO = new Money(0);

    public Money {
        if(cents < 0){
            throw new IllegalArgumentException("Money cannot be negative" + cents);
        }
    }

    public Money plus (Money other) {
        return new Money(Math.addExact(this.cents, other.cents));
    }   
}
