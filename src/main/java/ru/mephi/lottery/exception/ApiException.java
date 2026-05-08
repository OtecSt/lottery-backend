package ru.mephi.lottery.exception;

/**
 * Бизнес/HTTP-ошибки, которые контроллер должен превратить в JSON-ответ с заданным кодом.
 */
public class ApiException extends RuntimeException {

    private final int statusCode;

    public ApiException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int statusCode() { return statusCode; }
}
