namespace Rehla.Windows.Services;

/// <summary>Brief confirmations shown in the main window's InfoBar ("Added to queue", errors).</summary>
public static class Messages
{
    public static event Action<string, bool>? Posted;
    public static void Show(string text, bool error = false) => Posted?.Invoke(text, error);
}
