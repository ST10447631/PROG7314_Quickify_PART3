using Microsoft.AspNetCore.Mvc;
using Quickify.Api.Dtos;
using Quickify.Api.Services;

namespace Quickify.Api.Controllers;

/// <summary>
/// Base class for Quickify controllers: converts a ServiceResult into the matching
/// HTTP response so every endpoint returns errors in the same shape.
/// </summary>
[ApiController]
[Produces("application/json")]
public abstract class ApiControllerBase : ControllerBase
{
    protected IActionResult ToActionResult<T>(ServiceResult<T> result) => result.ErrorType switch
    {
        ServiceErrorType.None => Ok(result.Value),
        ServiceErrorType.NotFound => NotFound(new ErrorResponse(result.ErrorMessage!)),
        ServiceErrorType.Conflict => Conflict(new ErrorResponse(result.ErrorMessage!)),
        ServiceErrorType.Validation => BadRequest(new ErrorResponse(result.ErrorMessage!)),
        ServiceErrorType.Forbidden => StatusCode(StatusCodes.Status403Forbidden, new ErrorResponse(result.ErrorMessage!)),
        _ => StatusCode(StatusCodes.Status500InternalServerError, new ErrorResponse("Unexpected error."))
    };
}
