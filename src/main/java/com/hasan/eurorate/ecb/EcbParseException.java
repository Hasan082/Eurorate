package com.hasan.eurorate.ecb;

public class EcbParseException extends RuntimeException{
    public EcbParseException(String message) {
        super(message);
    }

    public EcbParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
