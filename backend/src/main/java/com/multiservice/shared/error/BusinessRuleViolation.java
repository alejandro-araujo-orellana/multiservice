package com.multiservice.shared.error;

public abstract class BusinessRuleViolation extends RuntimeException{
    private final String code;
    protected BusinessRuleViolation(String code, String message) {super(message); this.code = code;}
    public String code() {return code;}
}