package com.github.monodula.maven.analyzer;

public class PomReadException extends Exception {

    public PomReadException(String message) {
        super(message);
    }

    public PomReadException(String message, Throwable cause) {
        super(message, cause);
    }
}
