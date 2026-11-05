using Microsoft.Extensions.Logging;

namespace Quickify.Api.Services;

public interface IPushNotificationService
{
    Task SendPushAsync(string? fcmToken, string title, string body, string requestId);
}

public class PushNotificationService : IPushNotificationService
{
    private readonly ILogger<PushNotificationService> _logger;

    public PushNotificationService(ILogger<PushNotificationService> logger)
    {
        _logger = logger;
    }

    public async Task SendPushAsync(string? fcmToken, string title, string body, string requestId)
    {
        if (string.IsNullOrWhiteSpace(fcmToken))
        {
            _logger.LogWarning("Cannot send push: User has no FcmToken.");
            return;
        }

        // For the POE demo, we log this to prove the trigger works!
        _logger.LogInformation("🔔 [PUSH SENT] To Token: {Token} | {Title}: {Body} | RequestId: {RequestId}",
            fcmToken, title, body, requestId);

        await Task.CompletedTask;
    }
}namespace Quickify.Api.Services;

 public interface IPushNotificationService
 {
     Task SendPushAsync(string? fcmToken, string title, string body, string requestId);
 }