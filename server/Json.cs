using System.Text.Json;
using System.Text.Json.Serialization;
namespace Vitals.Server;

/// System.Text.Json throws on NaN/Infinity; sensors occasionally report them. Emit null / 0 instead.
public sealed class FiniteNullableFloat : JsonConverter<float?>
{
    public override float? Read(ref Utf8JsonReader r, Type t, JsonSerializerOptions o) => r.TokenType == JsonTokenType.Null ? null : r.GetSingle();
    public override void Write(Utf8JsonWriter w, float? v, JsonSerializerOptions o)
    { if (v is { } f && float.IsFinite(f)) w.WriteNumberValue(f); else w.WriteNullValue(); }
}
public sealed class FiniteFloat : JsonConverter<float>
{
    public override float Read(ref Utf8JsonReader r, Type t, JsonSerializerOptions o) => r.GetSingle();
    public override void Write(Utf8JsonWriter w, float v, JsonSerializerOptions o) => w.WriteNumberValue(float.IsFinite(v) ? v : 0f);
}
