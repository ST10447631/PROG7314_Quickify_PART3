namespace Quickify.Api.Services;

/// <summary>Why a service operation failed - mapped to an HTTP status by the controller.</summary>
public enum ServiceErrorType
{
    None,        // success -> 200
    NotFound,    // -> 404
    Conflict,    // -> 409 (e.g. role already set, quote cap reached)
    Validation,  // -> 400
    Forbidden    // -> 403 (e.g. customer trying to quote)
}

/// <summary>
/// Result of a service call: either a value, or an error type + message.
/// Keeps business rules in the service layer and HTTP concerns in the controller.
/// </summary>
public class ServiceResult<T>
{
    public T? Value { get; }
    public ServiceErrorType ErrorType { get; }
    public string? ErrorMessage { get; }
    public bool IsSuccess => ErrorType == ServiceErrorType.None;

    private ServiceResult(T? value, ServiceErrorType errorType, string? errorMessage)
    {
        Value = value;
        ErrorType = errorType;
        ErrorMessage = errorMessage;
    }

    public static ServiceResult<T> Ok(T value) => new(value, ServiceErrorType.None, null);
    public static ServiceResult<T> NotFound(string message) => new(default, ServiceErrorType.NotFound, message);
    public static ServiceResult<T> Conflict(string message) => new(default, ServiceErrorType.Conflict, message);
    public static ServiceResult<T> Validation(string message) => new(default, ServiceErrorType.Validation, message);
    public static ServiceResult<T> Forbidden(string message) => new(default, ServiceErrorType.Forbidden, message);
}