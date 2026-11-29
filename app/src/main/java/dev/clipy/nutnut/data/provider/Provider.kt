package dev.clipy.nutnut.data.provider

data class Provider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
)

data class ProviderPreset(
    val name: String,
    val baseUrl: String,
    val model: String,
    val hint: String,
)

val providerPresets = listOf(
    ProviderPreset(
        name = "OpenAI",
        baseUrl = "https://api.openai.com/v1",
        model = "gpt-4o-mini",
        hint = "模型名稱以 OpenAI 文件為準。",
    ),
    ProviderPreset(
        name = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        model = "openai/gpt-4o-mini",
        hint = "模型字串通常是「供應商／模型」。",
    ),
    ProviderPreset(
        name = "Groq",
        baseUrl = "https://api.groq.com/openai/v1",
        model = "llama-3.3-70b-versatile",
        hint = "模型名稱以 Groq 文件為準。",
    ),
    ProviderPreset(
        name = "DeepSeek",
        baseUrl = "https://api.deepseek.com/v1",
        model = "deepseek-chat",
        hint = "基礎網址需含 /v1。",
    ),
    ProviderPreset(
        name = "Gemini",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        model = "gemini-2.0-flash",
        hint = "使用 Google AI 的 OpenAI 相容端點。模型名稱請依文件調整。",
    ),
    ProviderPreset(
        name = "Ollama",
        baseUrl = "http://127.0.0.1:11434/v1",
        model = "llama3.2",
        hint = "127.0.0.1 是這支手機自己。若模型在別台電腦，請改成那台電腦的區域網路位址。金鑰可留空。",
    ),
    ProviderPreset(
        name = "自訂",
        baseUrl = "",
        model = "",
        hint = "填入任何相容端點的基礎網址、金鑰與模型。",
    ),
)
