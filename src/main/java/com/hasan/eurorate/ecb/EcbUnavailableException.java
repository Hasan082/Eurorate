package com.hasan.eurorate.ecb;

public class EcbUnavailableException extends  RuntimeException {
    public EcbUnavailableException(String message) {
        super(message);
    }

    public EcbUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
