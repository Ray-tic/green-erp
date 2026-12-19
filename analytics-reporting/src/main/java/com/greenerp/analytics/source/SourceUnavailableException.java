package com.greenerp.analytics.source;

public class SourceUnavailableException extends RuntimeException {

    public SourceUnavailableException(String source, Throwable cause) {
        super("Service " + source + " indisponible : " + cause.getMessage(), cause);
    }
}
