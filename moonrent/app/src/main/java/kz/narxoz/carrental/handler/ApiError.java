package kz.narxoz.carrental.handler;

public record ApiError(String code, String message, String correlationId) {
}
