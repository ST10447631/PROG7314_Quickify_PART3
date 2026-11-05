using Microsoft.EntityFrameworkCore;
using Quickify.Api.Data;
using Quickify.Api.Dtos;
using Quickify.Api.Models;

namespace Quickify.Api.Services;

/// <summary>
/// Enforces the job lifecycle state machine (UD3) and the final stage of
/// staged location disclosure: the exact address and both phone numbers are
/// released only once the customer confirms the callout time.
/// Every transition checks both the current status and who is asking.
/// </summary>
public class LifecycleService : ILifecycleService
{
    private const string NotFoundMessage = "Request not found.";

    private readonly QuickifyDbContext _db;
    private readonly IReliabilityService _reliability;
    private readonly IPushNotificationService _pushService;
    private readonly ILogger<LifecycleService> _logger;

    public LifecycleService(
        QuickifyDbContext db,
        IReliabilityService reliability,
        IPushNotificationService pushService,
        ILogger<LifecycleService> logger)
    {
        _db = db;
        _reliability = reliability;
        _pushService = pushService;
        _logger = logger;
    }

    // ---------- Accepted -> Confirmed ----------

    public async Task<ServiceResult<LifecycleResponse>> ConfirmTimeAsync(
        string uid, Guid requestId, ConfirmTimeRequest body, CancellationToken ct = default)
    {
        var request = await LoadAsync(requestId, ct);
        if (request is null) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        // Only the customer who owns the request can confirm
        if (request.CustomerId != uid) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        if (request.Status != RequestStatus.Accepted)
        {
            return ServiceResult<LifecycleResponse>.Conflict(
                $"A time can only be confirmed after a quote is accepted (current status: {request.Status}).");
        }

        var calloutTime = body.CalloutTime!.Value.ToUniversalTime();

        // Small grace window so a slightly stale clock on the phone does not fail the call
        if (calloutTime < DateTime.UtcNow.AddMinutes(-5))
        {
            return ServiceResult<LifecycleResponse>.Validation("The callout time must be in the future.");
        }

        if (calloutTime > DateTime.UtcNow.AddDays(14))
        {
            return ServiceResult<LifecycleResponse>.Validation("The callout time must be within the next 14 days.");
        }

        request.Status = RequestStatus.Confirmed;
        request.ConfirmedCalloutTime = calloutTime;

        await _db.SaveChangesAsync(ct);

        // Notify the provider that the customer confirmed the time
        var acceptedProviderId = AcceptedProviderId(request);
        if (acceptedProviderId is not null)
        {
            var provider = await _db.Users.FindAsync(new object[] { acceptedProviderId }, ct);
            if (provider?.FcmToken is not null)
            {
                _ = _pushService.SendPushAsync(
                    provider.FcmToken,
                    "Time Confirmed!",
                    $"The customer confirmed the callout for {calloutTime:HH:mm}. Get ready!",
                    requestId.ToString()
                );
            }
        }

        _logger.LogInformation(
            "Request {RequestId} confirmed for {CalloutTime} - address and contact details released to the accepted provider",
            requestId, calloutTime);

        return Respond(request, uid);
    }

    // ---------- Confirmed -> EnRoute ----------

    public async Task<ServiceResult<LifecycleResponse>> SetEnRouteAsync(string uid, Guid requestId, CancellationToken ct = default)
    {
        var request = await LoadAsync(requestId, ct);
        if (request is null) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        if (AcceptedProviderId(request) != uid) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        if (request.Status != RequestStatus.Confirmed)
        {
            return ServiceResult<LifecycleResponse>.Conflict(
                $"You can only go en route once the customer has confirmed a time (current status: {request.Status}).");
        }

        request.Status = RequestStatus.EnRoute;
        await _db.SaveChangesAsync(ct);

        // Notify the customer that the provider is on the way
        _ = _pushService.SendPushAsync(
            request.Customer.FcmToken,
            "Provider is on the way!",
            "Your provider is en route to your location.",
            requestId.ToString()
        );

        _logger.LogInformation("Provider {ProviderId} is en route to request {RequestId}", uid, requestId);
        return Respond(request, uid);
    }

    // ---------- Confirmed/EnRoute -> Completed ----------

    public async Task<ServiceResult<LifecycleResponse>> CompleteAsync(string uid, Guid requestId, CancellationToken ct = default)
    {
        var request = await LoadAsync(requestId, ct);
        if (request is null) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        if (AcceptedProviderId(request) != uid) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        if (request.Status is not (RequestStatus.Confirmed or RequestStatus.EnRoute))
        {
            return ServiceResult<LifecycleResponse>.Conflict(
                $"Only a confirmed job can be completed (current status: {request.Status}).");
        }

        request.Status = RequestStatus.Completed;
        request.CompletedAt = DateTime.UtcNow;

        await _db.SaveChangesAsync(ct);

        // Notify the customer to rate the job
        _ = _pushService.SendPushAsync(
            request.Customer.FcmToken,
            "Job Complete!",
            "The provider marked the job as complete. Please take a moment to rate them.",
            requestId.ToString()
        );

        // The completed count and the tier are both derived from history by the
        // reliability service, so nothing is incremented by hand here - two writers
        // on one field is how counts drift out of step with the data.
        await _reliability.RecalculateAsync(uid, ct);

        _logger.LogInformation("Request {RequestId} completed by provider {ProviderId}", requestId, uid);
        return Respond(request, uid);
    }

    // ---------- Cancel ----------

    public async Task<ServiceResult<LifecycleResponse>> CancelAsync(
        string uid, Guid requestId, CancelRequestRequest body, CancellationToken ct = default)
    {
        var request = await LoadAsync(requestId, ct);
        if (request is null) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        var isCustomer = request.CustomerId == uid;
        var isAcceptedProvider = AcceptedProviderId(request) == uid;
        if (!isCustomer && !isAcceptedProvider) return ServiceResult<LifecycleResponse>.NotFound(NotFoundMessage);

        if (request.Status is RequestStatus.Completed or RequestStatus.Cancelled or RequestStatus.Expired)
        {
            return ServiceResult<LifecycleResponse>.Conflict($"This request is already {request.Status}.");
        }

        var acceptedProviderId = AcceptedProviderId(request);

        request.Status = RequestStatus.Cancelled;

        // Recorded, not just logged: a provider abandoning a job they won counts
        // against their tier, and a customer cancelling must not.
        request.CancelledBy = uid;

        // Release any quotes still in play
        foreach (var quote in request.Quotes.Where(q => q.Status is QuoteStatus.Pending or QuoteStatus.Accepted))
        {
            quote.Status = QuoteStatus.Rejected;
        }

        await _db.SaveChangesAsync(ct);

        // Only a job that had been won affects anyone's standing.
        if (acceptedProviderId is not null)
        {
            await _reliability.RecalculateAsync(acceptedProviderId, ct);
        }

        _logger.LogInformation("Request {RequestId} cancelled by {Party}: {Reason}",
            requestId, isCustomer ? "customer" : "provider", body.Reason);

        return Respond(request, uid);
    }

    // ---------- Helpers ----------

    private async Task<ServiceRequest?> LoadAsync(Guid requestId, CancellationToken ct) =>
        await _db.ServiceRequests
            .Include(r => r.Customer)
            .Include(r => r.Quotes)
                .ThenInclude(q => q.Provider)
                    .ThenInclude(u => u.ProviderProfile)
            .FirstOrDefaultAsync(r => r.Id == requestId, ct);

    private static string? AcceptedProviderId(ServiceRequest request) =>
        request.Quotes.FirstOrDefault(q => q.Id == request.AcceptedQuoteId)?.ProviderId;

    /// <summary>
    /// Builds the response, applying staged disclosure:
    /// contact details and the exact address appear only from Confirmed onwards.
    /// </summary>
    private static ServiceResult<LifecycleResponse> Respond(ServiceRequest request, string uid)
    {
        var acceptedQuote = request.Quotes.FirstOrDefault(q => q.Id == request.AcceptedQuoteId);
        var provider = acceptedQuote?.Provider;

        var isOwner = request.CustomerId == uid;
        var confirmed = request.Status is RequestStatus.Confirmed or RequestStatus.EnRoute or RequestStatus.Completed;
        var disclosed = confirmed && (isOwner || acceptedQuote?.ProviderId == uid);

        return ServiceResult<LifecycleResponse>.Ok(new LifecycleResponse(
            request.Id,
            request.Status,
            request.ConfirmedCalloutTime,
            request.CompletedAt,
            disclosed,
            disclosed ? request.PreciseAddress : null,
            disclosed ? request.AccessNotes : null,
            disclosed && !isOwner ? request.Customer.Phone : null,
            disclosed && isOwner ? provider?.Phone : null,
            provider?.ProviderProfile?.BusinessName,
            acceptedQuote?.Amount));
    }
}