using System.Text.Json;
using System.Text.Json.Serialization;

namespace Rehla.Core;

/// <summary>Where Rehla keeps its files. Injected so tests can use a temporary folder.</summary>
public sealed class AppPaths
{
    public AppPaths(string root, string dataDir)
    {
        Root = root; DataDir = dataDir;
        Directory.CreateDirectory(Root);
    }
    /// <summary>Writable per-user folder (e.g. %LOCALAPPDATA%\Rehla).</summary>
    public string Root { get; }
    /// <summary>Read-only bundled data shipped with the app.</summary>
    public string DataDir { get; }
    public string Audio => Path.Combine(Root, "audio");
    public string Translations => Path.Combine(Root, "translations");
    public string Timings => Path.Combine(Root, "timings");
    public string File(string name) => Path.Combine(Root, name);

    public static AppPaths ForUser() => new(
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Rehla"),
        Path.Combine(AppContext.BaseDirectory, "Data"));
}

public static class Json
{
    public static readonly JsonSerializerOptions Options = new()
    {
        PropertyNameCaseInsensitive = true,
        WriteIndented = false,
        Converters = { new JsonStringEnumConverter() },
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
    };

    public static T? Read<T>(string path)
    {
        try { return System.IO.File.Exists(path) ? JsonSerializer.Deserialize<T>(System.IO.File.ReadAllText(path), Options) : default; }
        catch (JsonException) { return default; }
    }

    /// <summary>Writes atomically: a crash mid-write never leaves a half-written file.</summary>
    public static void Write<T>(string path, T value)
    {
        Directory.CreateDirectory(Path.GetDirectoryName(path)!);
        var tmp = path + ".tmp";
        System.IO.File.WriteAllText(tmp, JsonSerializer.Serialize(value, Options));
        System.IO.File.Move(tmp, path, overwrite: true);
    }
}
