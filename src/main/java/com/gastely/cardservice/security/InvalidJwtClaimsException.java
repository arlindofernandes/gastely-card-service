package com.gastely.cardservice.security;

public class InvalidJwtClaimsException extends RuntimeException {

    public InvalidJwtClaimsException() {
        super("JWT required claims are invalid");
    }
}
