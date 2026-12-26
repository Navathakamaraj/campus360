package com.campus360.exception;

import org.springframework.http.HttpStatus;

public class FileStorageException extends ApiException {
    public FileStorageException(HttpStatus status, String message) { super(status, message); }
    public FileStorageException(HttpStatus status, String message, Throwable cause) { super(status, message, cause); }
}
