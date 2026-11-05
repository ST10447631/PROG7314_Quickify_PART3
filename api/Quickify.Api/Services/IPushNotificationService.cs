namespace Quickify.Api.Services;

public interface IPushNotificationService
{
    Task SendPushAsync(string? fcmToken, string title, string body, string requestId);
}