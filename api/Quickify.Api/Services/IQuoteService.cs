using Quickify.Api.Dtos;

namespace Quickify.Api.Services;

/// <summary>Structured quoting (UD2): submit, list, withdraw and accept, with the 5-quote cap.</summary>
public interface IQuoteService
{
    /// <summary>Provider sends a quote on an open request in their category and radius.</summary>
    Task<ServiceResult<QuoteDto>> SubmitAsync(string uid, Guid requestId, SubmitQuoteRequest request, CancellationToken ct = default);

    /// <summary>Customer sees all active quotes on their request; a provider sees only their own.</summary>
    Task<ServiceResult<List<QuoteDto>>> ListAsync(string uid, Guid requestId, CancellationToken ct = default);

    /// <summary>Provider withdraws a pending quote, freeing a slot.</summary>
    Task<ServiceResult<QuoteDto>> WithdrawAsync(string uid, Guid quoteId, CancellationToken ct = default);

    /// <summary>Customer accepts one quote; all other pending quotes are rejected.</summary>
    Task<ServiceResult<AcceptQuoteResponse>> AcceptAsync(string uid, Guid requestId, AcceptQuoteRequest request, CancellationToken ct = default);
}