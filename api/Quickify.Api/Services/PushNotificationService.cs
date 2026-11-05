using FirebaseAdmin.Messaging;
using Microsoft.Extensions.Logging;

namespace Quickify.Api.Services;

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

        try
        {
            var message = new Message()
            {
                Token = fcmToken,
                Notification = new Notification() { Title = title, Body = body },
                Data = new Dictionary<string, string>() { { "requestId", requestId } }
            };

            string response = await FirebaseMessaging.DefaultInstance.SendAsync(message);
            _logger.LogInformation("Successfully sent push message: {Response}", response);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to send push notification to {Token}", fcmToken);
        }
    }
}